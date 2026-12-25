// Chalkin Sense — cliente BLE nativo (equivalente a sdk/js/client.js)
// Licencia: GPL-3.0
package es.chalkin.app.sense.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface SenseConnectionState {
    data object Disconnected : SenseConnectionState
    data object Scanning : SenseConnectionState
    data object Connecting : SenseConnectionState
    data class Connected(val name: String?, val mtu: Int) : SenseConnectionState
    data class Failed(val message: String) : SenseConnectionState
}

data class DiscoveredSenseDevice(
    val address: String,
    val name: String,
    val rssi: Int,
)

/**
 * Conexión GATT con el Chalkin Sense.
 *
 * Expone el estado de conexión y emite frames, respuestas de comandos y errores.
 * No conoce la UI ni el dominio de sesiones.
 */
class SenseBleClient(private val context: Context) {
    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow<SenseConnectionState>(SenseConnectionState.Disconnected)
    val state: StateFlow<SenseConnectionState> = _state.asStateFlow()

    private val _frames = MutableSharedFlow<SenseProtocol.ForceFrame>(extraBufferCapacity = 64)
    val frames: SharedFlow<SenseProtocol.ForceFrame> = _frames.asSharedFlow()

    private val _commands = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val commands: SharedFlow<String> = _commands.asSharedFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    private val _devices = MutableStateFlow<List<DiscoveredSenseDevice>>(emptyList())
    val devices: StateFlow<List<DiscoveredSenseDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val lock = Any()

    private var scannerCallback: ScanCallback? = null
    private var scanTimeoutJob: Job? = null
    private var connectionTimeoutJob: Job? = null
    private var notificationsFallbackJob: Job? = null

    @Volatile private var gatt: BluetoothGatt? = null
    @Volatile private var forceCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var ctrlCharacteristic: BluetoothGattCharacteristic? = null
    @Volatile private var mtu = 23
    @Volatile private var notificationsRequested = false
    @Volatile private var connectedEmitted = false
    private var lastSeq: Int? = null

    private val commandQueue = ArrayDeque<ByteArray>()
    private var commandInFlight = false

    val adapter: BluetoothAdapter?
        get() = bluetoothManager?.adapter

    fun isBleSupported(): Boolean = adapter != null

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    fun requiredPermissions(): Array<String> {
        val bluetooth = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            bluetooth + Manifest.permission.POST_NOTIFICATIONS
        } else {
            bluetooth
        }
    }

    fun hasPermissions(): Boolean = requiredPermissions().all { permission ->
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    /** En Android 10/11 el escaneo BLE también exige los servicios de ubicación. */
    fun isLocationServiceEnabled(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return true
        val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            ?: return false
        return manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    fun scanForDevices(durationMs: Long = 12_000) {
        val adapter = adapter ?: run {
            fail(context.getString(es.chalkin.app.R.string.ble_no_ble))
            return
        }
        if (!adapter.isEnabled) {
            fail(context.getString(es.chalkin.app.R.string.ble_disabled))
            return
        }
        if (!hasPermissions()) {
            fail(context.getString(es.chalkin.app.R.string.ble_missing_permissions))
            return
        }

        stopScan(updateState = false)
        _devices.value = emptyList()
        _scanning.value = true
        _state.value = SenseConnectionState.Scanning

        val scanner = adapter.bluetoothLeScanner ?: run {
            _scanning.value = false
            fail(context.getString(es.chalkin.app.R.string.ble_scanner_failed))
            return
        }

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(SenseProtocol.SERVICE_UUID))
                .build(),
            ScanFilter.Builder()
                .setDeviceName(SenseProtocol.DEVICE_NAME)
                .build(),
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                addDevice(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach(::addDevice)
            }

            override fun onScanFailed(errorCode: Int) {
                _scanning.value = false
                _state.value = SenseConnectionState.Disconnected
                emitError(context.getString(es.chalkin.app.R.string.ble_scan_failed, errorCode))
            }
        }
        scannerCallback = callback

        try {
            scanner.startScan(filters, settings, callback)
        } catch (error: SecurityException) {
            _scanning.value = false
            fail(context.getString(es.chalkin.app.R.string.ble_permission_denied))
            return
        }

        scanTimeoutJob?.cancel()
        scanTimeoutJob = scope.launch {
            delay(durationMs)
            stopScan(updateState = true)
        }
    }

    @SuppressLint("MissingPermission")
    private fun addDevice(result: ScanResult) {
        val name = result.scanRecord?.deviceName
            ?: result.device.name
            ?: SenseProtocol.DEVICE_NAME
        val device = DiscoveredSenseDevice(
            address = result.device.address,
            name = name,
            rssi = result.rssi,
        )
        val current = _devices.value.toMutableList()
        val index = current.indexOfFirst { it.address == device.address }
        if (index >= 0) {
            if (device.rssi > current[index].rssi) current[index] = device
        } else {
            current += device
        }
        _devices.value = current.sortedByDescending { it.rssi }
    }

    @SuppressLint("MissingPermission")
    fun stopScan(updateState: Boolean = true) {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        val scanner = adapter?.bluetoothLeScanner
        val callback = scannerCallback
        if (scanner != null && callback != null) {
            try {
                scanner.stopScan(callback)
            } catch (_: SecurityException) {
                // Sin permiso: no hay nada que detener.
            }
        }
        scannerCallback = null
        _scanning.value = false
        if (updateState && _state.value is SenseConnectionState.Scanning) {
            _state.value = SenseConnectionState.Disconnected
        }
    }

    @SuppressLint("MissingPermission")
    fun connectTo(address: String, name: String? = null) {
        val adapter = adapter ?: run {
            fail(context.getString(es.chalkin.app.R.string.ble_no_ble))
            return
        }
        if (!adapter.isEnabled) {
            fail(context.getString(es.chalkin.app.R.string.ble_disabled))
            return
        }
        if (!hasPermissions()) {
            fail(context.getString(es.chalkin.app.R.string.ble_missing_permissions))
            return
        }

        stopScan(updateState = false)
        disconnectInternal(close = true)

        val device = try {
            adapter.getRemoteDevice(address)
        } catch (error: IllegalArgumentException) {
            fail(context.getString(es.chalkin.app.R.string.ble_invalid_address))
            return
        }

        lastSeq = null
        mtu = 23
        notificationsRequested = false
        connectedEmitted = false

        // Android guarda el nombre del dispositivo si se ha visto antes.
        val displayName = name ?: try {
            device.name
        } catch (_: SecurityException) {
            null
        }
        _state.value = SenseConnectionState.Connecting

        try {
            gatt = device.connectGatt(
                context,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE,
            )
        } catch (error: SecurityException) {
            fail(context.getString(es.chalkin.app.R.string.ble_permission_denied))
            return
        }

        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = scope.launch {
            delay(15_000)
            if (!connectedEmitted) {
                disconnectInternal(close = true)
                fail(context.getString(es.chalkin.app.R.string.ble_connect_failed, displayName ?: SenseProtocol.DEVICE_NAME))
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        connectionTimeoutJob?.cancel()
        connectionTimeoutJob = null
        disconnectInternal(close = true)
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal(close: Boolean, updateState: Boolean = true) {
        val current = synchronized(lock) {
            notificationsFallbackJob?.cancel()
            notificationsFallbackJob = null
            commandQueue.clear()
            commandInFlight = false
            forceCharacteristic = null
            ctrlCharacteristic = null
            notificationsRequested = false
            connectedEmitted = false
            lastSeq = null
            val prev = gatt
            gatt = null
            prev
        }
        try {
            current?.disconnect()
            if (close) current?.close()
        } catch (_: SecurityException) {
            // Nada que cerrar sin permisos.
        }
        if (updateState) {
            _state.value = SenseConnectionState.Disconnected
        }
    }

    fun sendCommand(command: String) {
        val clean = command.trim()
        if (clean.isEmpty()) return
        val ready = synchronized(lock) {
            if (gatt == null || ctrlCharacteristic == null) {
                false
            } else {
                commandQueue.add(SenseProtocol.encodeCommand(clean))
                true
            }
        }
        if (!ready) {
            emitError(context.getString(es.chalkin.app.R.string.log_not_connected))
            return
        }
        pumpCommandQueue()
    }

    fun tare() = sendCommand(SenseProtocol.CMD_TARE)
    fun calibrate(kg: Double) {
        if (!kg.isFinite() || kg <= 0) {
            emitError(context.getString(es.chalkin.app.R.string.ble_invalid_mass))
            return
        }
        sendCommand("${SenseProtocol.CMD_CAL} $kg")
    }
    fun getCalibration() = sendCommand(SenseProtocol.CMD_GET_CAL)
    fun requestStats() = sendCommand(SenseProtocol.CMD_STATS)
    fun reset() = sendCommand(SenseProtocol.CMD_RESET)
    fun simPull() = sendCommand(SenseProtocol.CMD_SIM_PULL)
    fun setSimAuto(enabled: Boolean) =
        sendCommand("${SenseProtocol.CMD_SIM_AUTO} ${if (enabled) 1 else 0}")

    @SuppressLint("MissingPermission")
    private fun pumpCommandQueue() {
        val next = synchronized(lock) {
            if (commandInFlight) return
            val currentGatt = gatt ?: return
            val characteristic = ctrlCharacteristic ?: return
            val bytes = commandQueue.removeFirstOrNull() ?: return
            commandInFlight = true
            Triple(currentGatt, characteristic, bytes)
        }
        val (currentGatt, characteristic, bytes) = next
        characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        characteristic.value = bytes
        val started = try {
            currentGatt.writeCharacteristic(characteristic)
        } catch (error: SecurityException) {
            false
        }
        if (!started) {
            synchronized(lock) { commandInFlight = false }
            emitError(context.getString(es.chalkin.app.R.string.ble_send_failed))
        }
    }

    @SuppressLint("MissingPermission")
    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(
            gatt: BluetoothGatt,
            status: Int,
            newState: Int,
        ) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    if (status != BluetoothGatt.GATT_SUCCESS) {
                        disconnectInternal(close = true, updateState = false)
                        fail(context.getString(es.chalkin.app.R.string.ble_closed_during_setup))
                        return
                    }
                    connectionTimeoutJob?.cancel()
                    connectionTimeoutJob = null
                    gatt.discoverServices()
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    val previous = _state.value
                    disconnectInternal(close = true, updateState = false)
                    if (previous is SenseConnectionState.Connecting) {
                        fail(context.getString(es.chalkin.app.R.string.ble_closed_during_setup))
                    } else {
                        _state.value = SenseConnectionState.Disconnected
                    }
                }
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                disconnectInternal(close = true, updateState = false)
                fail(context.getString(es.chalkin.app.R.string.ble_discovery_failed))
                return
            }
            val service = gatt.getService(SenseProtocol.SERVICE_UUID) ?: run {
                disconnectInternal(close = true, updateState = false)
                fail(context.getString(es.chalkin.app.R.string.ble_service_missing))
                return
            }
            val force = service.getCharacteristic(SenseProtocol.FORCE_CHAR_UUID) ?: run {
                disconnectInternal(close = true, updateState = false)
                fail(context.getString(es.chalkin.app.R.string.ble_force_missing))
                return
            }
            val ctrl = service.getCharacteristic(SenseProtocol.CTRL_CHAR_UUID) ?: run {
                disconnectInternal(close = true, updateState = false)
                fail(context.getString(es.chalkin.app.R.string.ble_ctrl_missing))
                return
            }
            forceCharacteristic = force
            ctrlCharacteristic = ctrl

            val mtuRequested = gatt.requestMtu(247)
            if (!mtuRequested) {
                enableNotifications(gatt)
            } else {
                notificationsFallbackJob?.cancel()
                notificationsFallbackJob = scope.launch {
                    delay(1_500)
                    enableNotifications(gatt)
                }
            }
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            synchronized(lock) {
                notificationsFallbackJob?.cancel()
                notificationsFallbackJob = null
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    this@SenseBleClient.mtu = mtu
                }
            }
            enableNotifications(gatt)
        }

        @SuppressLint("MissingPermission")
        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int,
        ) {
            if (descriptor.uuid != CCC_UUID) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                val isForce = descriptor.characteristic.uuid == SenseProtocol.FORCE_CHAR_UUID
                disconnectInternal(close = true, updateState = false)
                fail(
                    context.getString(
                        if (isForce) {
                            es.chalkin.app.R.string.ble_force_notify_failed
                        } else {
                            es.chalkin.app.R.string.ble_ctrl_notify_failed
                        },
                    ),
                )
                return
            }
            if (descriptor.characteristic.uuid == SenseProtocol.FORCE_CHAR_UUID) {
                writeControlDescriptor(gatt)
            } else {
                markConnected()
            }
        }

        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            val value = characteristic.value ?: return
            handleCharacteristic(characteristic, value)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleCharacteristic(characteristic, value)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            if (characteristic.uuid == SenseProtocol.CTRL_CHAR_UUID) {
                synchronized(lock) { commandInFlight = false }
                pumpCommandQueue()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableNotifications(gatt: BluetoothGatt) {
        val chars = synchronized(lock) {
            if (notificationsRequested) return
            val force = forceCharacteristic ?: return
            val ctrl = ctrlCharacteristic ?: return
            notificationsRequested = true
            force to ctrl
        }
        val (force, ctrl) = chars

        gatt.setCharacteristicNotification(force, true)
        gatt.setCharacteristicNotification(ctrl, true)

        val descriptor = force.getDescriptor(CCC_UUID)
        if (descriptor == null) {
            disconnectInternal(close = true, updateState = false)
            fail(context.getString(es.chalkin.app.R.string.ble_force_notify_missing))
            return
        }
        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (!gatt.writeDescriptor(descriptor)) {
            disconnectInternal(close = true, updateState = false)
            fail(context.getString(es.chalkin.app.R.string.ble_force_notify_failed))
        }
    }

    @SuppressLint("MissingPermission")
    private fun writeControlDescriptor(gatt: BluetoothGatt) {
        val ctrl = ctrlCharacteristic ?: return
        val descriptor = ctrl.getDescriptor(CCC_UUID)
        if (descriptor == null) {
            disconnectInternal(close = true, updateState = false)
            fail(context.getString(es.chalkin.app.R.string.ble_ctrl_notify_missing))
            return
        }
        descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (!gatt.writeDescriptor(descriptor)) {
            disconnectInternal(close = true, updateState = false)
            fail(context.getString(es.chalkin.app.R.string.ble_ctrl_notify_failed))
        }
    }

    private fun markConnected() {
        val currentName = synchronized(lock) {
            if (connectedEmitted) return
            connectedEmitted = true
            connectionTimeoutJob?.cancel()
            connectionTimeoutJob = null
            try {
                gatt?.device?.name
            } catch (_: SecurityException) {
                null
            } ?: SenseProtocol.DEVICE_NAME
        }
        _state.value = SenseConnectionState.Connected(currentName, mtu)
    }

    private fun handleCharacteristic(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
    ) {
        when (characteristic.uuid) {
            SenseProtocol.FORCE_CHAR_UUID -> {
                val frame = try {
                    SenseProtocol.parseForceFrame(value)
                } catch (error: SenseProtocol.ProtocolException) {
                    emitError(context.getString(es.chalkin.app.R.string.ble_protocol_error, error.message))
                    return
                }
                val gap = synchronized(lock) {
                    val g = SenseProtocol.sequenceGap(lastSeq, frame.seq)
                    lastSeq = frame.seq
                    g
                }
                _frames.tryEmit(frame.copy(gap = gap))
            }

            SenseProtocol.CTRL_CHAR_UUID -> {
                _commands.tryEmit(SenseProtocol.decodeResponse(value))
            }
        }
    }

    private fun fail(message: String) {
        _state.value = SenseConnectionState.Failed(message)
        _errors.tryEmit(message)
    }

    private fun emitError(message: String) {
        _errors.tryEmit(message)
    }

    fun close() {
        stopScan(updateState = false)
        disconnect()
    }

    companion object {
        private val CCC_UUID: UUID =
            UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
