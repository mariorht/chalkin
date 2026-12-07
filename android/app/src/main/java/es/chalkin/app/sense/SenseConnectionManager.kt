package es.chalkin.app.sense

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import es.chalkin.app.sense.ble.DiscoveredSenseDevice
import es.chalkin.app.sense.ble.SenseBleClient
import es.chalkin.app.sense.ble.SenseProtocol
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single owner of the BLE client so the foreground service and the UI share the
 * same connection instead of creating two competing scanners.
 */
@Singleton
class SenseConnectionManager @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val client = SenseBleClient(context)

    val state = client.state
    val devices = client.devices
    val scanning = client.scanning
    val frames = client.frames
    val commands = client.commands
    val errors = client.errors

    fun hasPermissions(): Boolean = client.hasPermissions()

    fun requiredPermissions(): Array<String> = client.requiredPermissions()

    fun isBluetoothEnabled(): Boolean = client.isBluetoothEnabled()

    fun isLocationServiceEnabled(): Boolean = client.isLocationServiceEnabled()

    fun scan() = client.scanForDevices()

    fun connect(device: DiscoveredSenseDevice) = client.connectTo(device.address, device.name)

    fun disconnect() = client.disconnect()

    fun tare() = client.sendCommand(SenseProtocol.CMD_TARE)

    fun getCalibration() = client.sendCommand(SenseProtocol.CMD_GET_CAL)

    fun calibrate() = client.calibrate(10.0)
}
