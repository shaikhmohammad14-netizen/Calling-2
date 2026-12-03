package com.example.service

import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.InCallService
import android.telecom.VideoProfile
import androidx.annotation.RequiresApi
import com.example.data.local.UserPreferences
import com.example.util.CallLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ICallInCallService : InCallService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        CallStateManager.attachInCallService(this)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallStateManager.onTelecomCallAdded(applicationContext, call)
        val details = call.details
        val number = details?.handle?.schemeSpecificPart.orEmpty().ifBlank { "Unknown" }
        val name = details?.callerDisplayName?.takeIf { it.isNotBlank() } ?: number
        val incoming = call.state == Call.STATE_RINGING

        if (incoming) {
            serviceScope.launch {
                val prefs = UserPreferences(applicationContext)
                runCatching { prefs.recordIncomingCallTimestamp(System.currentTimeMillis()) }
                val settings = runCatching { prefs.settings.first() }.getOrNull()
                if (settings?.autoAnswerHeadset == true) {
                    delay(2_200L)
                    if (call.state == Call.STATE_RINGING && CallStateManager.isHeadsetOrBluetoothConnected()) {
                        runCatching { call.answer(VideoProfile.STATE_AUDIO_ONLY) }
                    }
                }
            }
        }

        CallLauncher.launchInCall(
            context = applicationContext,
            phoneNumber = number,
            callerName = name,
            avatarIndex = name.hashCode() and 0x7FFFFFFF,
            isIncoming = incoming,
        )
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallStateManager.onTelecomCallRemoved(applicationContext, call)
    }

    @Deprecated("Deprecated in API 34")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (Build.VERSION.SDK_INT < 34) {
            CallStateManager.onLegacyAudioStateChanged(audioState)
        }
    }

    @RequiresApi(34)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        CallStateManager.onCallEndpointChanged(callEndpoint)
    }

    @RequiresApi(34)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        CallStateManager.onAvailableCallEndpointsChanged(availableEndpoints)
    }

    @RequiresApi(34)
    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        CallStateManager.onMuteStateChanged(isMuted)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
        CallStateManager.attachInCallService(null)
    }
}
