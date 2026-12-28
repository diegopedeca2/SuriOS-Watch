package com.suri.suriosradar.v2

import android.app.Application
import android.os.SystemClock
import com.suri.suriosradar.FrameSequence
import com.suri.suriosradar.STALE_MS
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

data class RadarV2UiState(
    val displayState: RadarDisplayState = RadarDisplayState.DISCONNECTED,
    val connected: Boolean = false,
    val targets: List<RadarV2Target> = emptyList(),
    val targetCount: Int = 0,
    val movingTargetCount: Int = 0,
    val stillTargetCount: Int = 0,
    val presence: Boolean = false,
    val lastSequence: Int? = null,
    val lastFrameAtMillis: Long? = null,
    val lastFrameAgeMillis: Long? = null,
    val receivedFrames: Int = 0,
    val lostFrames: Int = 0,
    val error: String? = null,
    val permissionsGranted: Boolean = false
)

class RadarV2ViewModel(application: Application) : AndroidViewModel(application) {
    private val bleClient = RadarBleClient(
        application,
        RadarBleClient.V2_DATA_CHARACTERISTIC_UUID
    )
    private val sequenceTracker = FrameSequence()
    private val _uiState = MutableStateFlow(RadarV2UiState())
    private var presenceLastSeen = 0L
    private var expiryJob: Job? = null

    val uiState: StateFlow<RadarV2UiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            bleClient.status.collect(::onBleStatus)
        }
        viewModelScope.launch {
            bleClient.packets.collect(::onPacketBytes)
        }
        expiryJob = viewModelScope.launch {
            while (isActive) {
                expireEspHomeState(SystemClock.elapsedRealtime())
                delay(100L)
            }
        }
    }

    fun setPermissionsGranted(granted: Boolean) {
        _uiState.update { it.copy(permissionsGranted = granted) }
    }

    fun start() {
        if (_uiState.value.permissionsGranted) {
            bleClient.start()
        } else {
            _uiState.update { it.copy(displayState = RadarDisplayState.ERROR, error = "PERMISSIONS_REQUIRED") }
        }
    }

    fun stop() {
        bleClient.stop()
        clearSession()
    }

    private fun clearSession() {
        sequenceTracker.reset()
        presenceLastSeen = 0L
        _uiState.update { RadarV2UiState(permissionsGranted = it.permissionsGranted) }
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
        val packet = runCatching { RadarV2PacketCodec.decode(bytes) }.getOrElse { error ->
            _uiState.update { it.copy(error = error.message ?: "INVALID_PACKET") }
            return
        }
        if (bleClient.status.value.state != BleConnectionState.CONNECTED) return
        val now = SystemClock.elapsedRealtime()
        val missing = sequenceTracker.missing(packet.sequence, now) ?: return
        val activeTargets = packet.targets.filter { it.active }
        if (activeTargets.isNotEmpty()) presenceLastSeen = now

        _uiState.update { state ->
            state.copy(
                displayState = RadarDisplayState.RECEIVING,
                connected = true,
                targets = packet.targets,
                targetCount = packet.targetCount,
                movingTargetCount = packet.movingTargetCount,
                stillTargetCount = packet.stillTargetCount,
                presence = presenceLastSeen != 0L && now - presenceLastSeen < PRESENCE_TIMEOUT_MILLIS,
                lastSequence = packet.sequence,
                lastFrameAtMillis = now,
                lastFrameAgeMillis = 0L,
                receivedFrames = state.receivedFrames + 1,
                lostFrames = state.lostFrames + missing,
                error = null
            )
        }
    }

    private fun expireEspHomeState(now: Long) {
        _uiState.update { state ->
            val age = now - (state.lastFrameAtMillis ?: return@update state)
            val fresh = if (age < STALE_MS) state else state.copy(
                displayState = RadarDisplayState.CONNECTED, targets = emptyList(),
                targetCount = 0, movingTargetCount = 0, stillTargetCount = 0
            )
            fresh.copy(
                presence = presenceLastSeen != 0L && now - presenceLastSeen < PRESENCE_TIMEOUT_MILLIS,
                lastFrameAgeMillis = state.lastFrameAtMillis?.let { now - it }
            )
        }
    }

    override fun onCleared() {
        expiryJob?.cancel()
        bleClient.close()
    }

    private fun BleStatus.toDisplayState(): RadarDisplayState = when (state) {
        BleConnectionState.DISCONNECTED -> RadarDisplayState.DISCONNECTED
        BleConnectionState.SCANNING -> RadarDisplayState.SCANNING
        BleConnectionState.CONNECTING -> RadarDisplayState.CONNECTING
        BleConnectionState.CONNECTED -> RadarDisplayState.CONNECTED
        BleConnectionState.ERROR -> RadarDisplayState.ERROR
    }

    private companion object {
        const val PRESENCE_TIMEOUT_MILLIS = 5_000L
    }
}
