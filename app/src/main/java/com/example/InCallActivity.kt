package com.example

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.telecom.Call
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.DialerSettings
import com.example.data.local.ICallDatabase
import com.example.data.local.UserPreferences
import com.example.data.local.resolveIsDarkTheme
import com.example.data.model.CallDirection
import com.example.data.repository.AiIntelligenceRepository
import com.example.data.repository.PhoneRepository
import com.example.service.CallAudioRoute
import com.example.service.CallStateManager
import com.example.service.ICallScreeningService
import com.example.service.TelecomCallUiModel
import com.example.ui.screens.CallStage
import com.example.ui.screens.InCallScreen
import com.example.ui.theme.ICall27Theme
import com.example.util.CallLauncher
import com.example.util.CallerNameAnnouncer
import com.example.util.DialerFeedback
import com.example.util.FlipToSilenceDetector
import com.example.util.NotificationHelper
import com.example.util.PhoneNumberHelper
import com.example.util.RingVolumeRamper
import com.example.util.RoleAndSystemHelper
import com.example.util.SilenceRingerHelper
import com.example.worker.ReminderWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class InCallActivity : ComponentActivity() {

    private lateinit var feedback: DialerFeedback
    private var audioManager: AudioManager? = null
    private var previousSpeakerState = false
    private var previousMuteState = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        feedback = DialerFeedback(this)
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        runCatching {
            previousSpeakerState = audioManager?.isSpeakerphoneOn ?: false
            previousMuteState = audioManager?.isMicrophoneMute ?: false
        }

        val callerNameExtra = intent.getStringExtra(CallLauncher.EXTRA_CALLER_NAME).orEmpty().ifBlank { "Unknown" }
        val phoneNumberExtra = intent.getStringExtra(CallLauncher.EXTRA_PHONE_NUMBER).orEmpty()
        val rawContactId = intent.getLongExtra(CallLauncher.EXTRA_CONTACT_ID, -1L)
        val contactId: Long? = if (rawContactId > 0L) rawContactId else null
        val avatarIndexExtra = intent.getIntExtra(CallLauncher.EXTRA_AVATAR_INDEX, 0)
        val initialVideo = intent.getBooleanExtra(CallLauncher.EXTRA_IS_VIDEO, false)
        val initialIncoming = intent.getBooleanExtra(CallLauncher.EXTRA_IS_INCOMING, false)
        val labelExtra = intent.getStringExtra(CallLauncher.EXTRA_LABEL).orEmpty().ifBlank { "Mobile" }
        val simSlotExtra = intent.getIntExtra(CallLauncher.EXTRA_SIM_SLOT, 0)
        val photoUriExtra = intent.getStringExtra(CallLauncher.EXTRA_PHOTO_URI)
        val isPreviewOnly = intent.getBooleanExtra(CallLauncher.EXTRA_IS_PREVIEW, false)

        val database = ICallDatabase.getInstance(applicationContext)
        val repository = PhoneRepository(database.iCallDao(), applicationContext)
        val aiRepository = AiIntelligenceRepository(database.iCallDao(), applicationContext)
        val preferences = UserPreferences(applicationContext)

        val simSessionId = "local_${System.currentTimeMillis()}"

        setContent {
            val settings by preferences.settings.collectAsStateWithLifecycle(initialValue = DialerSettings())
            val contacts by repository.contacts.collectAsStateWithLifecycle(initialValue = emptyList())
            val numberTags by repository.numberTags.collectAsStateWithLifecycle(initialValue = emptyList())
            val telecomCalls by CallStateManager.calls.collectAsStateWithLifecycle()
            val hasSeenCall by CallStateManager.hasSeenCall.collectAsStateWithLifecycle()
            val telecomMuted by CallStateManager.isMuted.collectAsStateWithLifecycle()
            val telecomRoute by CallStateManager.currentRoute.collectAsStateWithLifecycle()
            val availableRoutes by CallStateManager.availableRoutes.collectAsStateWithLifecycle()

            val darkTheme = resolveIsDarkTheme(settings, isSystemInDarkTheme())

            // Determine whether we're driven by real Telecom InCallService or a local InCall session
            val hasRealTelecom = remember(telecomCalls) {
                telecomCalls.any { !it.id.startsWith("local_") }
            }

            // Register local session if Telecom hasn't pushed a real call (avoid empty calls finish at launch)
            LaunchedEffect(Unit) {
                if (!hasRealTelecom) {
                    CallStateManager.registerSimulatedSession(
                        TelecomCallUiModel(
                            id = simSessionId,
                            displayName = callerNameExtra,
                            phoneNumber = phoneNumberExtra,
                            state = if (initialIncoming) Call.STATE_RINGING else Call.STATE_DIALING,
                            connectTimeMillis = 0L,
                            isConference = false,
                            isHdAudio = true,
                            isVoLteOrWifi = true,
                            supportsVideo = initialVideo,
                            supportsRtt = false,
                            simSlot = simSlotExtra,
                            avatarIndex = avatarIndexExtra,
                            photoUri = photoUriExtra,
                            label = labelExtra,
                        )
                    )
                }
            }

            val primaryCall = telecomCalls.firstOrNull()
            val secondaryCall = telecomCalls.getOrNull(1)

            var simStage by remember {
                mutableStateOf(if (initialIncoming) CallStage.INCOMING else CallStage.CALLING)
            }
            var elapsedSeconds by remember { mutableIntStateOf(0) }
            var localMuted by remember { mutableStateOf(false) }
            var localRoute by remember {
                mutableStateOf(if (initialVideo) CallAudioRoute.SPEAKER else CallAudioRoute.EARPIECE)
            }
            var isAddCallActive by remember { mutableStateOf(false) }
            var isOnHold by remember { mutableStateOf(false) }
            var isKeypadOpen by remember { mutableStateOf(false) }
            var isContactsOpen by remember { mutableStateOf(false) }
            var dtmfEntered by remember { mutableStateOf("") }
            var logged by remember { mutableStateOf(false) }
            var aiAssistText by remember { mutableStateOf<String?>(null) }
            val scope = rememberCoroutineScope()

            val effectiveStage: CallStage = if (hasRealTelecom && primaryCall != null) {
                when (primaryCall.state) {
                    Call.STATE_RINGING -> CallStage.INCOMING
                    Call.STATE_DIALING, Call.STATE_CONNECTING -> CallStage.CALLING
                    Call.STATE_HOLDING -> CallStage.CONNECTED
                    Call.STATE_ACTIVE -> CallStage.CONNECTED
                    Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> CallStage.ENDED
                    else -> CallStage.CONNECTED
                }
            } else {
                simStage
            }
            val effectiveHold = if (hasRealTelecom && primaryCall != null) {
                primaryCall.isHolding
            } else {
                isOnHold
            }

            // Phase 1 fix #3: ONLY finish() after at least one call was seen AND all calls ended + 400ms grace
            LaunchedEffect(hasSeenCall, telecomCalls.size) {
                if (hasSeenCall && telecomCalls.isEmpty()) {
                    delay(400L)
                    if (CallStateManager.calls.value.isEmpty()) {
                        NotificationHelper.cancelOngoingCallNotification(applicationContext)
                        CallStateManager.releaseProximityWakeLock()
                        CallStateManager.resetSeenCallsIfIdle()
                        finish()
                    }
                }
            }

            // Local dial progression when running outside system Telecom role
            LaunchedEffect(hasRealTelecom, simStage) {
                if (!hasRealTelecom) {
                    if (simStage == CallStage.CALLING) {
                        delay(850L)
                        if (simStage == CallStage.CALLING) {
                            simStage = CallStage.RINGING
                            CallStateManager.updateSimulatedSessionState(simSessionId, Call.STATE_RINGING)
                        }
                    } else if (simStage == CallStage.RINGING) {
                        delay(1250L)
                        if (simStage == CallStage.RINGING) {
                            simStage = CallStage.CONNECTED
                            if (settings.vibrateOnConnect && settings.hapticsEnabled) {
                                feedback.performHeavyClick()
                            }
                            CallStateManager.updateSimulatedSessionState(
                                simSessionId,
                                Call.STATE_ACTIVE,
                                System.currentTimeMillis()
                            )
                        }
                    }
                }
            }

            // Call duration timer
            LaunchedEffect(effectiveStage, effectiveHold, primaryCall?.connectTimeMillis) {
                while (effectiveStage == CallStage.CONNECTED) {
                    if (hasRealTelecom && primaryCall != null && primaryCall.connectTimeMillis > 0L) {
                        elapsedSeconds = ((System.currentTimeMillis() - primaryCall.connectTimeMillis) / 1000L)
                            .toInt().coerceAtLeast(0)
                    } else if (!effectiveHold) {
                        elapsedSeconds += 1
                    }
                    delay(1_000L)
                }
            }

            // Proximity wake lock & Flash on ring
            DisposableEffect(effectiveStage, settings.pocketMode) {
                val shouldHoldProximity = settings.pocketMode && effectiveStage == CallStage.CONNECTED
                CallStateManager.updateProximityWakeLock(applicationContext, shouldHoldProximity)
                onDispose {
                    CallStateManager.releaseProximityWakeLock()
                }
            }

            LaunchedEffect(effectiveStage, settings.flashOnRing) {
                if (effectiveStage == CallStage.INCOMING && settings.flashOnRing) {
                    RoleAndSystemHelper.pulseFlashForIncomingCall(applicationContext) {
                        effectiveStage == CallStage.INCOMING
                    }
                }
            }

            val activeCallerName = primaryCall?.displayName ?: callerNameExtra
            val activeNumber = primaryCall?.phoneNumber ?: phoneNumberExtra
            val activeTag = remember(activeNumber, numberTags) {
                val norm = PhoneNumberHelper.normalizeComparableDigits(activeNumber)
                if (norm.isBlank()) null else numberTags.firstOrNull { it.normalizedNumber == norm }
            }
            val spamScore = remember(activeNumber) {
                if (contactId == null && activeNumber.isNotBlank()) {
                    ICallScreeningService.evaluateHeuristicSpamScore(activeNumber)
                } else 0
            }

            val announcer = remember(applicationContext) { CallerNameAnnouncer(applicationContext) }
            val ringRamper = remember(applicationContext) { RingVolumeRamper(applicationContext) }
            val flipDetector = remember(applicationContext) {
                FlipToSilenceDetector(applicationContext) {
                    SilenceRingerHelper.silenceIncomingRinger(applicationContext)
                    ringRamper.stopAndRestore()
                    announcer.stop()
                }
            }

            DisposableEffect(Unit) {
                onDispose {
                    announcer.shutdown()
                    flipDetector.stop()
                    ringRamper.stopAndRestore()
                }
            }

            DisposableEffect(
                effectiveStage,
                activeCallerName,
                settings.announceCallerName,
                settings.flipToSilence,
                settings.increasingRingVolume,
            ) {
                if (effectiveStage == CallStage.INCOMING) {
                    if (settings.announceCallerName) {
                        announcer.announceOnce(activeCallerName)
                    }
                    if (settings.flipToSilence) {
                        flipDetector.start()
                    }
                    if (settings.increasingRingVolume) {
                        ringRamper.startRamping(scope)
                    }
                } else {
                    announcer.stop()
                    flipDetector.stop()
                    ringRamper.stopAndRestore()
                }
                onDispose {
                    announcer.stop()
                    flipDetector.stop()
                    ringRamper.stopAndRestore()
                }
            }

            fun finishAndLogCall(direction: CallDirection = CallDirection.OUTGOING) {
                if (simStage == CallStage.ENDED && !hasRealTelecom) return
                simStage = CallStage.ENDED
                if (settings.hapticsEnabled) {
                    feedback.performHeavyClick()
                }
                NotificationHelper.cancelOngoingCallNotification(applicationContext)

                if (hasRealTelecom) {
                    CallStateManager.disconnectAllOrPrimary()
                } else {
                    scope.launch {
                        if (!logged && !isPreviewOnly) {
                            logged = true
                            repository.logCall(
                                contactId = contactId,
                                displayName = activeCallerName,
                                phoneNumber = activeNumber,
                                direction = direction,
                                durationSeconds = elapsedSeconds,
                                locationLabel = labelExtra,
                                simSlot = simSlotExtra,
                                spamScore = spamScore,
                            )
                        }
                        delay(350L)
                        CallStateManager.clearSimulatedSession(
                            id = simSessionId,
                            elapsedSeconds = elapsedSeconds,
                            recordCompleted = !isPreviewOnly,
                        )
                    }
                }
            }

            ICall27Theme(
                darkTheme = darkTheme,
                accentTheme = settings.accentTheme,
                glassIntensity = settings.glassIntensity,
                iconPack = settings.iconPack,
                uiDensity = settings.uiDensity,
            ) {
                InCallScreen(
                    callerName = activeCallerName,
                    phoneNumber = activeNumber,
                    label = primaryCall?.label ?: labelExtra,
                    avatarIndex = primaryCall?.avatarIndex ?: avatarIndexExtra,
                    photoUri = primaryCall?.photoUri ?: photoUriExtra,
                    simSlot = primaryCall?.simSlot ?: simSlotExtra,
                    callScreenStyle = settings.callScreenStyle,
                    stage = effectiveStage,
                    elapsedSeconds = elapsedSeconds,
                    isMuted = if (hasRealTelecom) telecomMuted else localMuted,
                    audioRoute = if (hasRealTelecom) telecomRoute else localRoute,
                    availableRoutes = availableRoutes,
                    secondaryCall = secondaryCall,
                    isConference = primaryCall?.isConference == true,
                    isHdAudio = primaryCall?.isHdAudio ?: true,
                    isVoLteOrWifi = primaryCall?.isVoLteOrWifi ?: true,
                    supportsVideo = primaryCall?.supportsVideo ?: initialVideo,
                    isAddCallActive = isAddCallActive,
                    isOnHold = effectiveHold,
                    isKeypadOpen = isKeypadOpen,
                    isContactsOpen = isContactsOpen,
                    dtmfEntered = dtmfEntered,
                    quickReplies = listOf(settings.quickReply1, settings.quickReply2, settings.quickReply3),
                    spamWarningScore = spamScore,
                    aiAssistText = aiAssistText,
                    contacts = contacts,
                    onMinimize = {
                        CallStateManager.setCallMinimized(true)
                        startActivity(
                            Intent(this@InCallActivity, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                        )
                        finish()
                    },
                    onToggleMute = {
                        if (hasRealTelecom) {
                            CallStateManager.toggleMute(!telecomMuted)
                        } else {
                            localMuted = !localMuted
                            runCatching { audioManager?.isMicrophoneMute = localMuted }
                        }
                        if (settings.hapticsEnabled) feedback.performLightTick()
                    },
                    onSelectAudioRoute = { route ->
                        if (hasRealTelecom) {
                            CallStateManager.setAudioRoute(route)
                        } else {
                            localRoute = route
                            runCatching {
                                audioManager?.isSpeakerphoneOn = (route == CallAudioRoute.SPEAKER)
                            }
                        }
                        if (settings.hapticsEnabled) feedback.performLightTick()
                    },
                    onAddCall = {
                        isAddCallActive = !isAddCallActive
                        startActivity(
                            Intent(this@InCallActivity, MainActivity::class.java).apply {
                                action = "com.example.ACTION_OPEN_KEYPAD"
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            }
                        )
                    },
                    onToggleHold = {
                        if (hasRealTelecom) {
                            CallStateManager.toggleHoldPrimary()
                        } else {
                            isOnHold = !isOnHold
                            CallStateManager.updateSimulatedSessionState(
                                simSessionId,
                                if (isOnHold) Call.STATE_HOLDING else Call.STATE_ACTIVE
                            )
                        }
                        if (settings.hapticsEnabled) feedback.performLightTick()
                    },
                    onSwapCalls = { CallStateManager.swapActiveCalls() },
                    onMergeCalls = { CallStateManager.mergeConferenceCalls() },
                    onToggleKeypad = {
                        isKeypadOpen = !isKeypadOpen
                        if (settings.hapticsEnabled) feedback.performLightTick()
                    },
                    onOpenContacts = { isContactsOpen = true },
                    onCloseContacts = { isContactsOpen = false },
                    onDtmfDigit = { digit ->
                        dtmfEntered = (dtmfEntered + digit).takeLast(18)
                        digit.firstOrNull()?.let { CallStateManager.sendDtmfTone(it) }
                        feedback.playDigit(
                            digit = digit,
                            tonesEnabled = settings.dtmfTonesEnabled,
                            hapticsEnabled = settings.hapticsEnabled,
                        )
                    },
                    onRequestRtt = {
                        CallStateManager.requestRttSession()
                        aiAssistText = "RTT requested on active carrier line."
                    },
                    onOpenAiAssist = {
                        scope.launch {
                            aiAssistText = "Preparing script…"
                            val res = aiRepository.generateCallScript(activeCallerName, "Ongoing call", settings)
                            aiAssistText = res.getOrElse { it.message ?: "AI assistant unavailable" }
                        }
                    },
                    onAnswerCall = {
                        if (settings.hapticsEnabled) feedback.performHeavyClick()
                        if (hasRealTelecom) {
                            CallStateManager.answerPrimaryOrRingingCall(initialVideo)
                        } else {
                            simStage = CallStage.CONNECTED
                            CallStateManager.updateSimulatedSessionState(
                                simSessionId,
                                Call.STATE_ACTIVE,
                                System.currentTimeMillis()
                            )
                        }
                    },
                    onDeclineCall = {
                        if (hasRealTelecom) {
                            CallStateManager.rejectPrimaryRingingCall()
                        } else {
                            finishAndLogCall(CallDirection.MISSED)
                        }
                    },
                    onRemindMe = {
                        ReminderWorker.schedule(applicationContext, activeCallerName, activeNumber, 15L)
                        if (hasRealTelecom) CallStateManager.rejectPrimaryRingingCall()
                        else finishAndLogCall(CallDirection.MISSED)
                    },
                    onQuickMessage = { template ->
                        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$activeNumber")).apply {
                            putExtra("sms_body", template)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        runCatching { startActivity(smsIntent) }
                        if (hasRealTelecom) CallStateManager.rejectPrimaryRingingCall()
                        else finishAndLogCall(CallDirection.MISSED)
                    },
                    onEndCall = {
                        finishAndLogCall(
                            if (initialIncoming) CallDirection.INCOMING else CallDirection.OUTGOING
                        )
                    },
                    isPreviewOnly = isPreviewOnly,
                    callerTagLabel = activeTag?.tagLabel,
                    callerTagNote = activeTag?.note,
                    flipToSilenceEnabled = settings.flipToSilence,
                )
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching {
            audioManager?.isSpeakerphoneOn = previousSpeakerState
            audioManager?.isMicrophoneMute = previousMuteState
        }
        CallStateManager.releaseProximityWakeLock()
        feedback.release()
    }
}
