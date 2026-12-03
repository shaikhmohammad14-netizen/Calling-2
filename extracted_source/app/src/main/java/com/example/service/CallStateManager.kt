package com.example.service

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.DisconnectCause
import android.telecom.InCallService
import android.telecom.VideoProfile
import androidx.annotation.RequiresApi
import com.example.util.NotificationHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

enum class CallAudioRoute(val label: String) {
    EARPIECE("iPhone"),
    SPEAKER("Speaker"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADSET("Headphones"),
}

data class TelecomCallUiModel(
    val id: String,
    val displayName: String,
    val phoneNumber: String,
    val state: Int,
    val connectTimeMillis: Long,
    val isConference: Boolean,
    val isHdAudio: Boolean,
    val isVoLteOrWifi: Boolean,
    val supportsVideo: Boolean,
    val supportsRtt: Boolean,
    val simSlot: Int = 0,
    val avatarIndex: Int = 0,
    val photoUri: String? = null,
    val label: String = "Mobile",
) {
    val isRinging: Boolean
        get() = state == Call.STATE_RINGING

    val isDialing: Boolean
        get() = state == Call.STATE_DIALING || state == Call.STATE_CONNECTING

    val isActive: Boolean
        get() = state == Call.STATE_ACTIVE

    val isHolding: Boolean
        get() = state == Call.STATE_HOLDING
}

data class LastCompletedCallSummary(
    val displayName: String,
    val phoneNumber: String,
    val durationSeconds: Int,
    val timestamp: Long,
    val wasShortOrFailed: Boolean = false,
)

object CallStateManager {
    private val activeTelecomCalls = linkedMapOf<String, Call>()
    private val callCallbacks = linkedMapOf<String, Call.Callback>()
    private var inCallServiceRef: WeakReference<InCallService>? = null
    private var proximityWakeLock: PowerManager.WakeLock? = null

    private val _calls = MutableStateFlow<List<TelecomCallUiModel>>(emptyList())
    val calls: StateFlow<List<TelecomCallUiModel>> = _calls.asStateFlow()

    private val _hasSeenCall = MutableStateFlow(false)
    val hasSeenCall: StateFlow<Boolean> = _hasSeenCall.asStateFlow()

    private val _isInCallServiceBound = MutableStateFlow(false)
    val isInCallServiceBound: StateFlow<Boolean> = _isInCallServiceBound.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _currentRoute = MutableStateFlow(CallAudioRoute.EARPIECE)
    val currentRoute: StateFlow<CallAudioRoute> = _currentRoute.asStateFlow()

    private val _availableRoutes = MutableStateFlow(listOf(CallAudioRoute.EARPIECE, CallAudioRoute.SPEAKER))
    val availableRoutes: StateFlow<List<CallAudioRoute>> = _availableRoutes.asStateFlow()

    private val _lastCompletedCall = MutableStateFlow<LastCompletedCallSummary?>(null)
    val lastCompletedCall: StateFlow<LastCompletedCallSummary?> = _lastCompletedCall.asStateFlow()

    private val _isCallMinimized = MutableStateFlow(false)
    val isCallMinimized: StateFlow<Boolean> = _isCallMinimized.asStateFlow()

    @Volatile
    private var availableEndpointMap: Map<CallAudioRoute, CallEndpoint> = emptyMap()

    fun attachInCallService(service: InCallService?) {
        inCallServiceRef = service?.let { WeakReference(it) }
        _isInCallServiceBound.value = service != null
    }

    fun isHeadsetOrBluetoothConnected(): Boolean {
        val current = _currentRoute.value
        if (current == CallAudioRoute.BLUETOOTH || current == CallAudioRoute.WIRED_HEADSET) return true
        return _availableRoutes.value.any {
            it == CallAudioRoute.BLUETOOTH || it == CallAudioRoute.WIRED_HEADSET
        }
    }

    fun setCallMinimized(minimized: Boolean) {
        _isCallMinimized.value = minimized
    }

    fun consumeLastCompletedCall() {
        _lastCompletedCall.value = null
    }

    fun resetSeenCallsIfIdle() {
        if (_calls.value.isEmpty()) {
            _hasSeenCall.value = false
            _isCallMinimized.value = false
        }
    }

    fun registerSimulatedSession(model: TelecomCallUiModel) {
        _hasSeenCall.value = true
        val current = _calls.value.filterNot { it.id == model.id }.toMutableList()
        current.add(0, model)
        _calls.value = current
    }

    fun updateSimulatedSessionState(id: String, newState: Int, connectTimeMillis: Long? = null) {
        _calls.value = _calls.value.map { item ->
            if (item.id == id) {
                item.copy(
                    state = newState,
                    connectTimeMillis = connectTimeMillis ?: item.connectTimeMillis,
                )
            } else item
        }
    }

    fun clearSimulatedSession(id: String, elapsedSeconds: Int, recordCompleted: Boolean = true) {
        val ending = _calls.value.firstOrNull { it.id == id }
        if (ending != null && recordCompleted) {
            _lastCompletedCall.value = LastCompletedCallSummary(
                displayName = ending.displayName,
                phoneNumber = ending.phoneNumber,
                durationSeconds = elapsedSeconds,
                timestamp = System.currentTimeMillis(),
                wasShortOrFailed = elapsedSeconds <= 5,
            )
        }
        _calls.value = _calls.value.filterNot { it.id == id }
        _isCallMinimized.value = false
    }

    fun onTelecomCallAdded(context: Context, call: Call) {
        val callId = "call_${System.identityHashCode(call)}"
        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                refreshTelecomCalls(context)
                if (state == Call.STATE_DISCONNECTED || state == Call.STATE_DISCONNECTING) {
                    NotificationHelper.cancelOngoingCallNotification(context)
                }
            }

            override fun onDetailsChanged(call: Call, details: Call.Details?) {
                refreshTelecomCalls(context)
            }

            override fun onChildrenChanged(call: Call, children: MutableList<Call>?) {
                refreshTelecomCalls(context)
            }
        }

        call.registerCallback(callback)
        activeTelecomCalls[callId] = call
        callCallbacks[callId] = callback
        _hasSeenCall.value = true
        refreshTelecomCalls(context)
    }

    fun onTelecomCallRemoved(context: Context, call: Call) {
        val callId = "call_${System.identityHashCode(call)}"
        callCallbacks.remove(callId)?.let { runCatching { call.unregisterCallback(it) } }
        activeTelecomCalls.remove(callId)

        val details = call.details
        val number = details?.handle?.schemeSpecificPart.orEmpty()
        val name = details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
        val connectTime = details?.connectTimeMillis ?: 0L
        val elapsedSec = if (connectTime > 0L) {
            ((System.currentTimeMillis() - connectTime) / 1000L).toInt().coerceAtLeast(0)
        } else 0
        val disconnectCode = runCatching { details?.disconnectCause?.code }.getOrNull()
        val shortOrFailed = elapsedSec <= 5 || disconnectCode in setOf(
            DisconnectCause.BUSY,
            DisconnectCause.ERROR,
            DisconnectCause.REJECTED,
            DisconnectCause.MISSED,
            DisconnectCause.CANCELED,
        )

        if (number.isNotBlank()) {
            _lastCompletedCall.value = LastCompletedCallSummary(
                displayName = name,
                phoneNumber = number,
                durationSeconds = elapsedSec,
                timestamp = System.currentTimeMillis(),
                wasShortOrFailed = shortOrFailed,
            )
        }

        refreshTelecomCalls(context)
        if (activeTelecomCalls.isEmpty()) {
            NotificationHelper.cancelOngoingCallNotification(context)
            _isCallMinimized.value = false
            releaseProximityWakeLock()
        }
    }

    @Suppress("DEPRECATION")
    fun onLegacyAudioStateChanged(audioState: CallAudioState?) {
        audioState ?: return
        _isMuted.value = audioState.isMuted
        _currentRoute.value = when (audioState.route) {
            CallAudioState.ROUTE_SPEAKER -> CallAudioRoute.SPEAKER
            CallAudioState.ROUTE_BLUETOOTH -> CallAudioRoute.BLUETOOTH
            CallAudioState.ROUTE_WIRED_HEADSET -> CallAudioRoute.WIRED_HEADSET
            else -> CallAudioRoute.EARPIECE
        }
        val routes = buildList {
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_EARPIECE != 0) add(CallAudioRoute.EARPIECE)
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_SPEAKER != 0) add(CallAudioRoute.SPEAKER)
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH != 0) add(CallAudioRoute.BLUETOOTH)
            if (audioState.supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET != 0) add(CallAudioRoute.WIRED_HEADSET)
        }
        if (routes.isNotEmpty()) _availableRoutes.value = routes
    }

    @RequiresApi(34)
    fun onCallEndpointChanged(endpoint: CallEndpoint) {
        _currentRoute.value = when (endpoint.endpointType) {
            CallEndpoint.TYPE_SPEAKER -> CallAudioRoute.SPEAKER
            CallEndpoint.TYPE_BLUETOOTH -> CallAudioRoute.BLUETOOTH
            CallEndpoint.TYPE_WIRED_HEADSET -> CallAudioRoute.WIRED_HEADSET
            else -> CallAudioRoute.EARPIECE
        }
    }

    @RequiresApi(34)
    fun onAvailableCallEndpointsChanged(endpoints: List<CallEndpoint>) {
        val mapped = linkedMapOf<CallAudioRoute, CallEndpoint>()
        endpoints.forEach { ep ->
            val route = when (ep.endpointType) {
                CallEndpoint.TYPE_SPEAKER -> CallAudioRoute.SPEAKER
                CallEndpoint.TYPE_BLUETOOTH -> CallAudioRoute.BLUETOOTH
                CallEndpoint.TYPE_WIRED_HEADSET -> CallAudioRoute.WIRED_HEADSET
                else -> CallAudioRoute.EARPIECE
            }
            if (!mapped.containsKey(route)) mapped[route] = ep
        }
        availableEndpointMap = mapped
        if (mapped.isNotEmpty()) {
            _availableRoutes.value = mapped.keys.toList()
        }
    }

    fun onMuteStateChanged(muted: Boolean) {
        _isMuted.value = muted
    }

    fun toggleMute(muted: Boolean) {
        _isMuted.value = muted
        runCatching { inCallServiceRef?.get()?.setMuted(muted) }
    }

    fun setAudioRoute(route: CallAudioRoute) {
        _currentRoute.value = route
        val service = inCallServiceRef?.get() ?: return
        if (Build.VERSION.SDK_INT >= 34) {
            setAudioRouteApi34(service, route)
        } else {
            @Suppress("DEPRECATION")
            val mask = when (route) {
                CallAudioRoute.SPEAKER -> CallAudioState.ROUTE_SPEAKER
                CallAudioRoute.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
                CallAudioRoute.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
                CallAudioRoute.EARPIECE -> CallAudioState.ROUTE_EARPIECE
            }
            @Suppress("DEPRECATION")
            runCatching { service.setAudioRoute(mask) }
        }
    }

    @RequiresApi(34)
    private fun setAudioRouteApi34(service: InCallService, route: CallAudioRoute) {
        val target = availableEndpointMap[route] ?: return
        runCatching {
            service.requestCallEndpointChange(target, service.mainExecutor) {}
        }
    }

    fun answerPrimaryOrRingingCall(video: Boolean = false) {
        val ringing = activeTelecomCalls.values.firstOrNull { it.state == Call.STATE_RINGING }
        ringing?.answer(
            if (video) VideoProfile.STATE_BIDIRECTIONAL else VideoProfile.STATE_AUDIO_ONLY
        )
    }

    fun rejectPrimaryRingingCall() {
        val ringing = activeTelecomCalls.values.firstOrNull { it.state == Call.STATE_RINGING }
        ringing?.reject(false, null)
    }

    fun disconnectAllOrPrimary() {
        val target = activeTelecomCalls.values.firstOrNull()
        target?.disconnect()
        if (activeTelecomCalls.isEmpty()) {
            _calls.value = emptyList()
        }
    }

    fun disconnectCall(callId: String) {
        activeTelecomCalls[callId]?.disconnect()
    }

    fun toggleHoldPrimary() {
        val call = activeTelecomCalls.values.firstOrNull {
            it.state == Call.STATE_ACTIVE || it.state == Call.STATE_HOLDING
        } ?: return
        if (call.state == Call.STATE_HOLDING) call.unhold() else call.hold()
    }

    fun swapActiveCalls() {
        val list = activeTelecomCalls.values.toList()
        if (list.size >= 2) {
            val held = list.firstOrNull { it.state == Call.STATE_HOLDING }
            val active = list.firstOrNull { it.state == Call.STATE_ACTIVE }
            active?.hold()
            held?.unhold()
        }
    }

    fun mergeConferenceCalls() {
        val primary = activeTelecomCalls.values.firstOrNull() ?: return
        val conferencable = primary.conferenceableCalls.firstOrNull()
        if (conferencable != null) {
            runCatching { primary.conference(conferencable) }
        } else {
            runCatching { primary.mergeConference() }
        }
    }

    fun sendDtmfTone(digit: Char) {
        val active = activeTelecomCalls.values.firstOrNull() ?: return
        runCatching {
            active.playDtmfTone(digit)
            active.stopDtmfTone()
        }
    }

    fun requestRttSession() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val active = activeTelecomCalls.values.firstOrNull() ?: return
            runCatching { active.sendRttRequest() }
        }
    }

    fun updateProximityWakeLock(context: Context, enabled: Boolean) {
        if (!enabled) {
            releaseProximityWakeLock()
            return
        }
        runCatching {
            if (proximityWakeLock == null) {
                val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                if (pm != null && pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
                    proximityWakeLock = pm.newWakeLock(
                        PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,
                        "iCall27:InCallProximity"
                    )
                }
            }
            if (proximityWakeLock?.isHeld == false) {
                proximityWakeLock?.acquire(60 * 60 * 1000L)
            }
        }
    }

    fun releaseProximityWakeLock() {
        runCatching {
            if (proximityWakeLock?.isHeld == true) {
                proximityWakeLock?.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
            }
        }
    }

    private fun refreshTelecomCalls(context: Context) {
        val models = activeTelecomCalls.entries.map { (id, call) ->
            val details = call.details
            val number = details?.handle?.schemeSpecificPart.orEmpty()
            val name = details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number.ifBlank { "Unknown" }
            val props = details?.callProperties ?: 0
            val caps = details?.callCapabilities ?: 0
            val isHd = (props and Call.Details.PROPERTY_HIGH_DEF_AUDIO) != 0
            val isWifi = (props and Call.Details.PROPERTY_WIFI) != 0
            val isConf = (props and Call.Details.PROPERTY_CONFERENCE) != 0 || call.children.isNotEmpty()
            val supportsVideo = (caps and Call.Details.CAPABILITY_SUPPORTS_VT_LOCAL_TX) != 0
            val supportsRtt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                runCatching { call.isRttActive }.getOrDefault(false)
            } else false

            TelecomCallUiModel(
                id = id,
                displayName = name,
                phoneNumber = number,
                state = call.state,
                connectTimeMillis = details?.connectTimeMillis ?: 0L,
                isConference = isConf,
                isHdAudio = isHd,
                isVoLteOrWifi = isWifi || isHd,
                supportsVideo = supportsVideo,
                supportsRtt = supportsRtt,
                avatarIndex = name.hashCode() and 0x7FFFFFFF,
            )
        }
        _calls.value = models

        val first = models.firstOrNull()
        if (first != null && first.state != Call.STATE_DISCONNECTED) {
            val status = when {
                first.isRinging -> "Incoming Call"
                first.isHolding -> "On Hold"
                first.isDialing -> "Calling…"
                else -> "Ongoing Call"
            }
            NotificationHelper.showOngoingCallNotification(
                context = context,
                callerName = first.displayName,
                phoneNumber = first.phoneNumber,
                status = status,
            )
        }
    }
}
