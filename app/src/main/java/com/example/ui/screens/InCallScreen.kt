package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.Tty
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CallScreenStyle
import com.example.data.model.ContactEntity
import com.example.service.CallAudioRoute
import com.example.service.TelecomCallUiModel
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.rememberIsReducedMotion
import com.example.ui.components.rememberJellyPressScale
import com.example.ui.theme.AvatarPalette
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSBlueDark
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSRedDark
import com.example.ui.theme.IOSTeal
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.PhoneNumberHelper

enum class CallStage {
    INCOMING,
    CALLING,
    RINGING,
    CONNECTED,
    ENDED,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InCallScreen(
    callerName: String,
    phoneNumber: String,
    label: String,
    avatarIndex: Int,
    photoUri: String?,
    simSlot: Int,
    callScreenStyle: CallScreenStyle,
    stage: CallStage,
    elapsedSeconds: Int,
    isMuted: Boolean,
    audioRoute: CallAudioRoute,
    availableRoutes: List<CallAudioRoute>,
    secondaryCall: TelecomCallUiModel?,
    isConference: Boolean,
    isHdAudio: Boolean,
    isVoLteOrWifi: Boolean,
    supportsVideo: Boolean,
    isAddCallActive: Boolean,
    isOnHold: Boolean,
    isKeypadOpen: Boolean,
    isContactsOpen: Boolean,
    dtmfEntered: String,
    quickReplies: List<String>,
    spamWarningScore: Int,
    aiAssistText: String?,
    contacts: List<ContactEntity>,
    onMinimize: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectAudioRoute: (CallAudioRoute) -> Unit,
    onAddCall: () -> Unit,
    onToggleHold: () -> Unit,
    onSwapCalls: () -> Unit,
    onMergeCalls: () -> Unit,
    onToggleKeypad: () -> Unit,
    onOpenContacts: () -> Unit,
    onCloseContacts: () -> Unit,
    onDtmfDigit: (String) -> Unit,
    onRequestRtt: () -> Unit,
    onOpenAiAssist: () -> Unit,
    onAnswerCall: () -> Unit,
    onDeclineCall: () -> Unit,
    onRemindMe: () -> Unit,
    onQuickMessage: (String) -> Unit,
    onEndCall: () -> Unit,
    isPreviewOnly: Boolean = false,
    callerTagLabel: String? = null,
    callerTagNote: String? = null,
    flipToSilenceEnabled: Boolean = false,
) {
    if (isKeypadOpen) {
        BackHandler(onBack = onToggleKeypad)
    }

    val reducedMotion = rememberIsReducedMotion()
    val posterPair = AvatarPalette[Math.floorMod(avatarIndex, AvatarPalette.size)]
    val isRinging = stage == CallStage.CALLING || stage == CallStage.RINGING || stage == CallStage.INCOMING
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showQuickReplySheet by remember { mutableStateOf(false) }

    val statusText = when {
        stage == CallStage.ENDED -> stringResource(R.string.incall_status_ended)
        stage == CallStage.INCOMING -> "$label • Incoming Call"
        isOnHold -> stringResource(R.string.incall_status_on_hold)
        stage == CallStage.CALLING -> stringResource(R.string.incall_status_calling)
        stage == CallStage.RINGING -> stringResource(R.string.incall_status_ringing)
        else -> PhoneNumberHelper.formatDuration(elapsedSeconds)
    }

    val initials = remember(callerName) {
        val parts = callerName.trim().split(" ").filter { it.isNotEmpty() }
        when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 && parts[0].first().isLetter() -> parts[0].first().uppercaseChar().toString()
            else -> "#"
        }
    }

    val infinite = rememberInfiniteTransition(label = "incall_ring_pulse")
    val ringPulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ring_pulse_progress",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Contact photo poster blur or dynamic accent canvas
        if (callScreenStyle == CallScreenStyle.POSTER && !photoUri.isNullOrBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .blur(40.dp)
                    .alpha(0.65f),
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            if (callScreenStyle == CallScreenStyle.POSTER) {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            posterPair.first.copy(alpha = 0.68f),
                            posterPair.second.copy(alpha = 0.52f),
                            Color(0xFF0A0A10),
                        )
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(posterPair.first.copy(alpha = 0.62f), Color.Transparent),
                        center = Offset(size.width * 0.25f, size.height * 0.22f),
                        radius = size.width * 0.78f,
                    ),
                    center = Offset(size.width * 0.25f, size.height * 0.22f),
                    radius = size.width * 0.78f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(posterPair.second.copy(alpha = 0.52f), Color.Transparent),
                        center = Offset(size.width * 0.80f, size.height * 0.42f),
                        radius = size.width * 0.72f,
                    ),
                    center = Offset(size.width * 0.80f, size.height * 0.42f),
                    radius = size.width * 0.72f,
                )
            }
            drawRect(color = Color.Black.copy(alpha = if (callScreenStyle == CallScreenStyle.POSTER) 0.45f else 0.76f))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isPreviewOnly) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(IOSAmberWarm.copy(alpha = 0.24f))
                        .border(1.dp, IOSAmberWarm.copy(alpha = 0.60f), RoundedCornerShape(18.dp))
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("incall_preview_banner"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "UI-ONLY PREVIEW • NOT A CARRIER CALL",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                    )
                }
            }

            // Top bar: Minimize + SIM + Audio Route + HD/VoLTE/Video badges
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InCallPillButton(
                    icon = Icons.Filled.KeyboardArrowDown,
                    label = "Minimize",
                    onClick = onMinimize,
                    testTag = "incall_minimize_button",
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BadgeChip("SIM ${simSlot + 1}")
                    BadgeChip(audioRoute.label)
                    if (isHdAudio) BadgeChip("HD")
                    if (isVoLteOrWifi) BadgeChip("VoLTE")
                    if (isConference) BadgeChip("Conference")
                    if (supportsVideo) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Carrier Video Capable",
                            tint = IOSTeal,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }

            // Call-waiting second call banner
            if (secondaryCall != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.16f))
                        .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = secondaryCall.displayName,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (secondaryCall.isHolding) "On Hold" else "2nd Line",
                            color = Color.White.copy(alpha = 0.70f),
                            fontSize = 12.sp,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InCallPillButton(Icons.Filled.SwapCalls, "Swap", onSwapCalls, "incall_swap_btn")
                        InCallPillButton(Icons.AutoMirrored.Filled.CallMerge, "Merge", onMergeCalls, "incall_merge_btn")
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Caller Poster Header
            AnimatedVisibility(
                visible = !isKeypadOpen,
                enter = fadeIn() + scaleIn(initialScale = 0.94f),
                exit = fadeOut() + scaleOut(targetScale = 0.94f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(128.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isRinging && !reducedMotion) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val baseR = 52.dp.toPx()
                                val maxR = 63.dp.toPx()
                                val currentR = baseR + (maxR - baseR) * ringPulse
                                val ringAlpha = (1f - ringPulse) * 0.55f
                                drawCircle(
                                    color = Color.White.copy(alpha = ringAlpha),
                                    radius = currentR,
                                    style = Stroke(width = 2.dp.toPx()),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(104.dp)
                                .clip(RoundedCornerShape(52.dp))
                                .border(
                                    width = 2.dp,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            Color.White.copy(alpha = 0.72f),
                                            Color.White.copy(alpha = 0.18f),
                                        )
                                    ),
                                    shape = RoundedCornerShape(52.dp),
                                )
                                .padding(4.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContactAvatar(
                                initials = initials,
                                gradientIndex = avatarIndex,
                                photoUri = photoUri,
                                size = 94.dp,
                                fontSize = 32.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = callerName,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 34.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-0.8).sp,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("incall_caller_name"),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = statusText,
                        fontFamily = if (stage == CallStage.CONNECTED && !isOnHold) {
                            SpaceGroteskFontFamily
                        } else {
                            PlusJakartaFontFamily
                        },
                        fontWeight = FontWeight.Medium,
                        fontSize = 17.sp,
                        color = Color.White.copy(alpha = 0.70f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("incall_status_pill"),
                    )

                    if (!callerTagLabel.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val noteSuffix = callerTagNote?.trim()?.takeIf { it.isNotBlank() }?.let { " • ${it.take(36)}" }.orEmpty()
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(IOSAmberWarm.copy(alpha = 0.22f))
                                .border(1.dp, IOSAmberWarm.copy(alpha = 0.50f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                                .testTag("incall_tag_badge"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.Label, contentDescription = "Number Tag", tint = IOSAmberWarm, modifier = Modifier.size(14.dp))
                            Text(
                                text = "$callerTagLabel$noteSuffix",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    if (spamWarningScore >= 65) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(IOSAmberWarm.copy(alpha = 0.22f))
                                .border(1.dp, IOSAmberWarm.copy(alpha = 0.50f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Filled.WarningAmber, contentDescription = "Spam risk", tint = IOSAmberWarm, modifier = Modifier.size(15.dp))
                            Text(
                                text = "Suspected Spam ($spamWarningScore% risk)",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    if (!aiAssistText.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = aiAssistText,
                                color = Color.White.copy(alpha = 0.92f),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // In-Call DTMF Drawer when Keypad is open
            AnimatedVisibility(
                visible = isKeypadOpen,
                enter = fadeIn() + slideInVertically(initialOffsetY = { it / 6 }),
                exit = fadeOut() + slideOutVertically(targetOffsetY = { it / 6 }),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = dtmfEntered.ifEmpty { callerName },
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Light,
                        fontSize = 32.sp,
                        letterSpacing = (-0.8).sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    InCallDtmfPad(onDigit = onDtmfDigit)
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (stage == CallStage.INCOMING) {
                if (flipToSilenceEnabled) {
                    Row(
                        modifier = Modifier
                            .padding(bottom = 12.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VolumeOff,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.80f),
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Flip face down to silence",
                            color = Color.White.copy(alpha = 0.80f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                ) {
                    InCallGlassChip(
                        icon = Icons.Filled.Alarm,
                        label = stringResource(R.string.action_remind_me),
                        onClick = onRemindMe,
                        testTag = "incall_remind_chip",
                    )
                    InCallGlassChip(
                        icon = Icons.AutoMirrored.Filled.Message,
                        label = stringResource(R.string.action_message),
                        onClick = { showQuickReplySheet = true },
                        testTag = "incall_message_chip",
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    InCallActionCircle(
                        icon = Icons.Filled.CallEnd,
                        label = stringResource(R.string.action_decline),
                        color = IOSRedDark,
                        onClick = onDeclineCall,
                        testTag = "incall_decline_button",
                    )
                    InCallActionCircle(
                        icon = Icons.Filled.Call,
                        label = stringResource(R.string.action_answer),
                        color = IOSGreenDark,
                        onClick = onAnswerCall,
                        testTag = "incall_answer_button",
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            } else {
                // Utility chips above the 3x2 grid (AI Call Script / Summary & RTT)
                if (!isKeypadOpen) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        InCallPillButton(
                            icon = Icons.Filled.AutoAwesome,
                            label = "AI Script",
                            onClick = onOpenAiAssist,
                            testTag = "incall_ai_script_button",
                        )
                        InCallPillButton(
                            icon = Icons.Filled.Tty,
                            label = "RTT",
                            onClick = onRequestRtt,
                            testTag = "incall_rtt_button",
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                AnimatedContent(
                    targetState = isKeypadOpen,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "incall_controls",
                ) { keypadShown ->
                    if (!keypadShown) {
                        val speakerIcon = when (audioRoute) {
                            CallAudioRoute.BLUETOOTH -> Icons.Filled.BluetoothAudio
                            CallAudioRoute.WIRED_HEADSET -> Icons.Filled.Headphones
                            else -> Icons.AutoMirrored.Filled.VolumeUp
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                InCallGlassCircleButton(
                                    icon = Icons.Filled.MicOff,
                                    label = stringResource(R.string.incall_mute),
                                    active = isMuted,
                                    onClick = onToggleMute,
                                    testTag = "incall_mute_button",
                                )
                                InCallGlassCircleButton(
                                    icon = Icons.Filled.Dialpad,
                                    label = stringResource(R.string.incall_keypad),
                                    active = false,
                                    onClick = onToggleKeypad,
                                    testTag = "incall_keypad_button",
                                )
                                InCallGlassCircleButton(
                                    icon = speakerIcon,
                                    label = if (audioRoute == CallAudioRoute.EARPIECE) {
                                        stringResource(R.string.incall_speaker)
                                    } else {
                                        audioRoute.label
                                    },
                                    active = audioRoute != CallAudioRoute.EARPIECE,
                                    onClick = {
                                        if (availableRoutes.size > 2) {
                                            showAudioRouteSheet = true
                                        } else {
                                            val next = if (audioRoute == CallAudioRoute.SPEAKER) {
                                                CallAudioRoute.EARPIECE
                                            } else {
                                                CallAudioRoute.SPEAKER
                                            }
                                            onSelectAudioRoute(next)
                                        }
                                    },
                                    onLongClick = { showAudioRouteSheet = true },
                                    testTag = "incall_speaker_button",
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                            ) {
                                InCallGlassCircleButton(
                                    icon = Icons.Filled.AddIcCall,
                                    label = stringResource(R.string.incall_add_call),
                                    active = isAddCallActive,
                                    onClick = onAddCall,
                                    testTag = "incall_add_call_button",
                                )
                                InCallGlassCircleButton(
                                    icon = Icons.Filled.Pause,
                                    label = stringResource(R.string.incall_hold),
                                    active = isOnHold,
                                    onClick = onToggleHold,
                                    testTag = "incall_hold_button",
                                )
                                InCallGlassCircleButton(
                                    icon = Icons.Filled.Contacts,
                                    label = stringResource(R.string.incall_contacts),
                                    active = false,
                                    onClick = onOpenContacts,
                                    testTag = "incall_contacts_button",
                                )
                            }
                        }
                    } else {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            pressedScale = 0.92f,
                            onClick = onToggleKeypad,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("incall_hide_keypad_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Hide Keypad",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Hide Keypad",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                // Wide Red End Capsule (72dp tall, soft red glow)
                val endInteraction = remember { MutableInteractionSource() }
                val endScale = rememberJellyPressScale(
                    interactionSource = endInteraction,
                    pressedScale = 0.92f,
                    dampingRatio = 0.45f,
                )
                val endShape = RoundedCornerShape(36.dp)

                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(86.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(IOSRedDark.copy(alpha = 0.44f), Color.Transparent),
                            ),
                            radius = size.width * 0.48f,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .graphicsLayer {
                                scaleX = endScale
                                scaleY = endScale
                            }
                            .shadow(
                                elevation = 20.dp,
                                shape = endShape,
                                ambientColor = IOSRedDark.copy(alpha = 0.45f),
                                spotColor = IOSRedDark.copy(alpha = 0.55f),
                            )
                            .clip(endShape)
                            .background(Brush.verticalGradient(listOf(IOSRedDark, Color(0xFFD9241B))))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.26f), Color.Transparent)
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.14f))
                                ),
                                shape = endShape,
                            )
                            .clickable(
                                interactionSource = endInteraction,
                                indication = ripple(bounded = true, color = Color.White),
                                onClick = onEndCall,
                            )
                            .testTag("incall_end_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = stringResource(R.string.action_end_call),
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (showAudioRouteSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAudioRouteSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Audio Route", style = MaterialTheme.typography.titleLarge)
                availableRoutes.forEach { route ->
                    val selected = route == audioRoute
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        onClick = {
                            onSelectAudioRoute(route)
                            showAudioRouteSheet = false
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = route.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (selected) {
                                Text("Active", style = MaterialTheme.typography.labelLarge, color = IOSBlueDark)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuickReplySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQuickReplySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Reply with Message", style = MaterialTheme.typography.titleLarge)
                quickReplies.forEach { template ->
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        onClick = {
                            showQuickReplySheet = false
                            onQuickMessage(template)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = template,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                }
            }
        }
    }

    if (isContactsOpen) {
        ModalBottomSheet(
            onDismissRequest = onCloseContacts,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
            ) {
                Text(
                    text = stringResource(R.string.title_contacts),
                    style = MaterialTheme.typography.titleLarge,
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(contacts, key = { it.id }) { contact ->
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = onCloseContacts,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ContactAvatar(
                                    initials = contact.initials,
                                    gradientIndex = contact.avatarGradientIndex,
                                    photoUri = contact.photoUri,
                                    size = 40.dp,
                                    fontSize = 14.sp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeChip(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.14f))
            .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            color = Color.White.copy(alpha = 0.90f),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun InCallPillButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberJellyPressScale(interaction, pressedScale = 0.92f)
    Box(
        modifier = Modifier
            .height(36.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = Color.White),
                onClick = onClick,
            )
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(15.dp))
            Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun InCallGlassCircleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberJellyPressScale(
        interactionSource = interaction,
        pressedScale = 0.92f,
        dampingRatio = 0.45f,
    )
    val shape = RoundedCornerShape(38.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (active) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = 16.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.30f),
                        spotColor = Color.Black.copy(alpha = 0.40f),
                    )
                    .clip(shape)
                    .background(Color.White)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(bounded = true),
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                    .testTag(testTag),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color(0xFF101014),
                    modifier = Modifier.size(28.dp),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .shadow(
                        elevation = 16.dp,
                        shape = shape,
                        ambientColor = Color.Black.copy(alpha = 0.38f),
                        spotColor = Color.Black.copy(alpha = 0.48f),
                    )
                    .clip(shape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.22f),
                                Color.White.copy(alpha = 0.12f),
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.48f),
                                Color.White.copy(alpha = 0.12f),
                            )
                        ),
                        shape = shape,
                    )
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(bounded = true, color = Color.White),
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                    .testTag(testTag),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            color = Color.White.copy(alpha = 0.88f),
        )
    }
}

@Composable
private fun InCallGlassChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberJellyPressScale(interaction, pressedScale = 0.92f)
    val shape = RoundedCornerShape(30.dp)

    Box(
        modifier = Modifier
            .height(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Color.White.copy(alpha = 0.16f))
            .border(1.dp, Color.White.copy(alpha = 0.34f), shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(bounded = true, color = Color.White),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun InCallActionCircle(
    icon: ImageVector,
    label: String,
    color: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    val interaction = remember { MutableInteractionSource() }
    val scale = rememberJellyPressScale(interaction, pressedScale = 0.92f)
    val shape = RoundedCornerShape(39.dp)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(78.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = 18.dp,
                    shape = shape,
                    ambientColor = color.copy(alpha = 0.45f),
                    spotColor = color.copy(alpha = 0.55f),
                )
                .clip(shape)
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.55f), shape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple(bounded = true, color = Color.White),
                    onClick = onClick,
                )
                .testTag(testTag),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(32.dp),
            )
        }

        Text(
            text = label,
            fontFamily = PlusJakartaFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            color = Color.White.copy(alpha = 0.90f),
        )
    }
}

@Composable
private fun InCallDtmfPad(
    onDigit: (String) -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("*", "0", "#"),
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                row.forEach { d ->
                    val interaction = remember { MutableInteractionSource() }
                    val scale = rememberJellyPressScale(interaction, pressedScale = 0.92f)
                    val shape = RoundedCornerShape(34.dp)
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                            }
                            .clip(shape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .border(1.dp, Color.White.copy(alpha = 0.32f), shape)
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(bounded = true, color = Color.White),
                                onClick = { onDigit(d) },
                            )
                            .testTag("incall_dtmf_$d"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = d,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Light,
                            fontSize = 26.sp,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
}
