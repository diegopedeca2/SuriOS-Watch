package com.suri.suriosradar.mini

import android.app.Application
import android.os.SystemClock
import com.suri.suriosradar.FrameSequence
import com.suri.suriosradar.STALE_MS
import android.util.Log
import com.suri.suriosradar.LiveRadar
import com.suri.suriosradar.Detection
import com.suri.suriosradar.Track
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suri.suriosradar.RadarDisplayState
import com.suri.suriosradar.ble.BleConnectionState
import com.suri.suriosradar.ble.BleStatus
import com.suri.suriosradar.ble.RadarBleClient
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class RadarMiniUiState(
    val displayState: RadarDisplayState = RadarDisplayState.DISCONNECTED,
    val connected: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val packet: RadarMiniPacket? = null,
    val rangeMm: Int = 6000,
    val mirrored: Boolean = false,
    val demo: Boolean = false,
    val lastSequence: Int? = null,
    val lastFrameAtMillis: Long? = null,
    val lastFrameAgeMillis: Long? = null,
    val receivedFrames: Int = 0,
    val lostFrames: Int = 0,
    val error: String? = null,
    val permissionsGranted: Boolean = false
)

class RadarMiniViewModel(application: Application) : AndroidViewModel(application) {
    private val bleClient = RadarBleClient(
        application,
        RadarBleClient.V2_DATA_CHARACTERISTIC_UUID
    )
    private val radar = LiveRadar()
    private val sequenceTracker = FrameSequence()
    private val _uiState = MutableStateFlow(RadarMiniUiState())
    private var ageJob: Job? = null

    val uiState: StateFlow<RadarMiniUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            bleClient.status.collect(::onBleStatus)
        }
        viewModelScope.launch {
            bleClient.packets.collect(::onPacketBytes)
        }
        ageJob = viewModelScope.launch {
            while (isActive) {
                updateFrameAge()
                delay(100L)
            }
        }
    }

    fun setPermissionsGranted(granted: Boolean) {
        _uiState.update { it.copy(permissionsGranted = granted) }
    }

    fun start() {
        if (_uiState.value.permissionsGranted) {
            Log.i("RadarMini", "starting BLE scan")
            _uiState.update { it.copy(displayState = RadarDisplayState.SCANNING, error = null) }
            bleClient.start()
        } else {
            Log.w("RadarMini", "BLE permissions are missing")
            _uiState.update {
                it.copy(displayState = RadarDisplayState.ERROR, error = "PERMISSIONS_REQUIRED")
            }
        }
    }

    fun stop() {
        bleClient.stop()
        clearSession()
    }

    fun toggleRange() {
        val nextRange = if (_uiState.value.rangeMm >= 6000) 3000 else 6000
        _uiState.update { it.copy(rangeMm = nextRange) }
    }

    fun toggleMirror() {
        _uiState.update { it.copy(mirrored = !it.mirrored) }
    }

    fun toggleDemo() {
        _uiState.update { it.copy(demo = !it.demo) }
    }

    private fun clearSession() {
        sequenceTracker.reset()
        radar.reset()
        _uiState.update { RadarMiniUiState(permissionsGranted = it.permissionsGranted,
            mirrored = it.mirrored, rangeMm = it.rangeMm, demo = it.demo) }
    }

    private fun onBleStatus(status: BleStatus) {
        if (status.state != BleConnectionState.CONNECTED) clearSession()
        _uiState.update { state ->
            state.copy(
                displayState = status.toDisplayState(),
                connected = status.state == BleConnectionState.CONNECTED,
                error = status.detail.takeUnless { status.state != BleConnectionState.ERROR }
            )
        }
    }

    private fun onPacketBytes(bytes: ByteArray) {
        val packet = runCatching { RadarMiniPacketCodec.decode(bytes) }.getOrElse { error ->
            _uiState.update { it.copy(error = error.message ?: "INVALID_PACKET") }
            return
        }
        if (bleClient.status.value.state != BleConnectionState.CONNECTED) return
        val now = SystemClock.elapsedRealtime()
        val missing = sequenceTracker.missing(packet.sequence, now) ?: return
        val tracks = radar.observe(packet.targets.filter { it.hasTarget }.map {
            Detection(it.slot, it.xMm.toFloat(), it.yMm.toFloat())
        }, now)
        _uiState.update { state ->
            state.copy(
                displayState = RadarDisplayState.RECEIVING,
                connected = true,
                tracks = tracks,
                packet = packet,
                lastSequence = packet.sequence,
                lastFrameAtMillis = now,
                lastFrameAgeMillis = 0L,
                receivedFrames = state.receivedFrames + 1,
                lostFrames = state.lostFrames + missing,
                error = null
            )
        }
    }

    private fun updateFrameAge() {
        val now = SystemClock.elapsedRealtime()
        _uiState.update { state ->
            val age = now - (state.lastFrameAtMillis ?: return@update state)
            if (age >= STALE_MS) state.copy(packet = null, tracks = emptyList(),
                displayState = RadarDisplayState.CONNECTED, lastFrameAgeMillis = STALE_MS)
            else state.copy(lastFrameAgeMillis = age)
        }
    }

    override fun onCleared() {
        ageJob?.cancel()
        bleClient.close()
    }

    private fun BleStatus.toDisplayState(): RadarDisplayState = when (state) {
        BleConnectionState.DISCONNECTED -> RadarDisplayState.DISCONNECTED
        BleConnectionState.SCANNING -> RadarDisplayState.SCANNING
        BleConnectionState.CONNECTING -> RadarDisplayState.CONNECTING
        BleConnectionState.CONNECTED -> RadarDisplayState.CONNECTED
        BleConnectionState.ERROR -> RadarDisplayState.ERROR
    }
}
