package es.chalkin.app.ui.sense

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import es.chalkin.app.sense.SenseConnectionManager
import es.chalkin.app.sense.SenseForegroundService
import es.chalkin.app.sense.ble.DiscoveredSenseDevice
import es.chalkin.app.sense.ble.SenseConnectionState
import es.chalkin.app.sense.ble.SenseProtocol
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.max

data class SenseUiState(
    val connection: SenseConnectionState = SenseConnectionState.Disconnected,
    val scanning: Boolean = false,
    val devices: List<DiscoveredSenseDevice> = emptyList(),
    val currentKg: Double = 0.0,
    val peakKg: Double = 0.0,
    val calibration: String? = null,
    val error: String? = null,
)

@HiltViewModel
class SenseViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: SenseConnectionManager,
) : ViewModel() {

    private val _ui = MutableStateFlow(SenseUiState())
    val ui = _ui.asStateFlow()

    init {
        viewModelScope.launch {
            client.state.collect { state ->
                _ui.value = _ui.value.copy(connection = state)
            }
        }
        viewModelScope.launch {
            client.devices.collect { devices ->
                _ui.value = _ui.value.copy(devices = devices)
            }
        }
        viewModelScope.launch {
            client.scanning.collect { scanning ->
                _ui.value = _ui.value.copy(scanning = scanning)
            }
        }
        viewModelScope.launch {
            client.frames.collect { frame ->
                var peak = _ui.value.peakKg
                var current = _ui.value.currentKg
                frame.samples.forEach { sample ->
                    current = sample.kg
                    peak = max(peak, sample.kg)
                }
                _ui.value = _ui.value.copy(currentKg = current, peakKg = peak)
            }
        }
        viewModelScope.launch {
            client.commands.collect { command ->
                if (_ui.value.calibration == null || command.contains("zero=")) {
                    _ui.value = _ui.value.copy(calibration = command.trim())
                }
            }
        }
        viewModelScope.launch {
            client.errors.collect { error ->
                _ui.value = _ui.value.copy(error = error)
            }
        }
    }

    fun hasPermissions(): Boolean = client.hasPermissions()

    fun requiredPermissions(): Array<String> = client.requiredPermissions()

    fun isBluetoothEnabled(): Boolean = client.isBluetoothEnabled()

    fun isLocationServiceEnabled(): Boolean = client.isLocationServiceEnabled()

    fun scan() {
        _ui.value = _ui.value.copy(error = null)
        client.scan()
    }

    fun connect(device: DiscoveredSenseDevice) {
        _ui.value = _ui.value.copy(error = null)
        ContextCompat.startForegroundService(
            context,
            android.content.Intent(context, SenseForegroundService::class.java),
        )
        client.connect(device)
    }

    fun disconnect() {
        client.disconnect()
        context.stopService(android.content.Intent(context, SenseForegroundService::class.java))
    }

    fun tare() = client.tare()

    fun getCalibration() = client.getCalibration()

    fun calibrate() = client.calibrate()

    fun clearError() {
        _ui.value = _ui.value.copy(error = null)
    }

    override fun onCleared() {
        // The foreground service keeps the sensor connected when leaving the
        // lab screen; disconnect explicitly if the service is not running.
        super.onCleared()
    }
}
