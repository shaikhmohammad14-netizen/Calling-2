package com.example.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.model.ContactEntity
import com.example.data.repository.FrequentCallerSummary
import com.example.data.repository.SpamRiskResult
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.rememberJellyPressScale
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.IOSRedDark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.PhoneNumberHelper
import com.example.util.RoleAndSystemHelper

private data class KeypadKeySpec(
    val digit: String,
    val letters: String,
)

private val keypadRows = listOf(
    listOf(KeypadKeySpec("1", "VM"), KeypadKeySpec("2", "ABC"), KeypadKeySpec("3", "DEF")),
    listOf(KeypadKeySpec("4", "GHI"), KeypadKeySpec("5", "JKL"), KeypadKeySpec("6", "MNO")),
    listOf(KeypadKeySpec("7", "PQRS"), KeypadKeySpec("8", "TUV"), KeypadKeySpec("9", "WXYZ")),
    listOf(KeypadKeySpec("*", ""), KeypadKeySpec("0", "+"), KeypadKeySpec("#", "")),
)

private val countryRegions = listOf(
    "US" to "+1 US/CA",
    "GB" to "+44 UK",
    "IN" to "+91 IN",
    "ES" to "+34 ES",
    "FR" to "+33 FR",
    "AE" to "+971 AE",
    "JP" to "+81 JP",
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KeypadScreen(
    digits: String,
    regionIso: String,
    selectedSimSlot: Int,
    matchedContacts: List<ContactEntity>,
    spamInsight: SpamRiskResult?,
    onRegionChange: (String) -> Unit,
    onCycleSim: () -> Unit,
    onDigitPress: (String) -> Unit,
    onZeroLongPress: () -> Unit,
    onOneLongPressVoicemail: () -> Unit,
    onSpeedDialLongPress: (Int) -> Unit,
    onPasteNumber: (String) -> Unit,
    onBackspace: () -> Unit,
    onClearAll: () -> Unit,
    onCallClick: (String, ContactEntity?) -> Unit,
    onAddNumberClick: (String) -> Unit,
    onOpenSettings: () -> Unit,
    contentBottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
    frequentlyCalled: List<FrequentCallerSummary> = emptyList(),
    hideCallerIdNextCall: Boolean = false,
    hideCallerIdPrefix: String = "*31#",
    onToggleHideCallerId: () -> Unit = {},
    onOpenMedicalId: () -> Unit = {},
    onOpenSmartSearch: () -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isDark = LocalIsDarkTheme.current
    val simSlots = remember(context) { RoleAndSystemHelper.getSimSlots(context) }
    val activeSim = simSlots.getOrElse(selectedSimSlot % simSlots.size) { simSlots.first() }
    val numberMeta = remember(digits, regionIso) {
        PhoneNumberHelper.inspectNumber(digits, regionIso, context)
    }
    val formattedNumber = numberMeta.formatted
    var showRegionMenu by remember { mutableStateOf(false) }
    var clipboardCandidate by remember { mutableStateOf<String?>(null) }
    var dismissedClipboard by remember { mutableStateOf<String?>(null) }

    fun readForegroundClipboardNumber() {
        runCatching {
            val sysClip = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = sysClip?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                ?: clipboard.getText()?.text
                ?: ""
            val clean = PhoneNumberHelper.digitsOnly(clipText)
            val digitCount = clean.count { it.isDigit() }
            clipboardCandidate = if (digitCount in 5..20 && clean != dismissedClipboard) clean else null
        }
    }

    // Read clipboard ONLY when foregrounded (ON_RESUME) — never in background
    DisposableEffect(lifecycleOwner) {
        readForegroundClipboardNumber()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                readForegroundClipboardNumber()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(bottom = contentBottomPadding.calculateBottomPadding()),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top bar: Region + Medical ID (left) + Smart Search / Paste / Settings (right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            pressedScale = 0.92f,
                            onClick = { showRegionMenu = true },
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("keypad_region_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Public,
                                    contentDescription = "Region",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = regionIso,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showRegionMenu,
                            onDismissRequest = { showRegionMenu = false },
                        ) {
                            countryRegions.forEach { (iso, label) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        onRegionChange(iso)
                                        showRegionMenu = false
                                    },
                                )
                            }
                        }
                    }

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        pressedScale = 0.92f,
                        onClick = onOpenMedicalId,
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("keypad_medical_id_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MedicalServices,
                                contentDescription = "Medical ID and Emergency",
                                tint = IOSRedDark,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "ICE",
                                style = MaterialTheme.typography.labelMedium,
                                color = IOSRedDark,
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        pressedScale = 0.92f,
                        onClick = onOpenSmartSearch,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("keypad_smart_search_button"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Smart Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        pressedScale = 0.92f,
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            val clean = PhoneNumberHelper.digitsOnly(clip)
                            if (clean.isNotEmpty()) {
                                onPasteNumber(clean)
                            }
                        },
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("keypad_paste_button"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = "Paste number",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        pressedScale = 0.92f,
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("keypad_settings_button"),
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.action_settings),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // Clipboard suggestion chip (foreground only, shown when a valid number is copied)
            val shownClip = clipboardCandidate?.takeIf { it != digits }
            AnimatedVisibility(visible = shownClip != null) {
                if (shownClip != null) {
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier
                            .padding(top = 8.dp)
                            .testTag("keypad_clipboard_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentPaste,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = "Call ${PhoneNumberHelper.formatDisplayNumber(shownClip)}?",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Text(
                                text = "Paste",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onPasteNumber(shownClip)
                                        dismissedClipboard = shownClip
                                        clipboardCandidate = null
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                            Text(
                                text = "Call",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isDark) IOSGreenDark else IOSGreenLight,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        dismissedClipboard = shownClip
                                        clipboardCandidate = null
                                        onCallClick(shownClip, null)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp),
                            )
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss clipboard suggestion",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable {
                                        dismissedClipboard = shownClip
                                        clipboardCandidate = null
                                    },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.36f))

            // Hero Number Display (44sp, light weight, tight tracking, auto-shrink)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val numberFontSize = when {
                    formattedNumber.length > 16 -> 24.sp
                    formattedNumber.length > 13 -> 30.sp
                    formattedNumber.length > 10 -> 36.sp
                    else -> 44.sp
                }

                Text(
                    text = formattedNumber.ifEmpty { " " },
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Light,
                    fontSize = numberFontSize,
                    lineHeight = (numberFontSize.value + 6f).sp,
                    letterSpacing = (-1.6).sp,
                    color = if (numberMeta.isEmergency) IOSRedDark else MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("keypad_number_display"),
                )

                // Region/line type/spam indicator pill
                if (digits.isNotEmpty()) {
                    Row(
                        modifier = Modifier.padding(top = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (numberMeta.isEmergency) {
                            Icon(
                                imageVector = Icons.Filled.LocalHospital,
                                contentDescription = "Emergency",
                                tint = IOSRedDark,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Emergency Service",
                                style = MaterialTheme.typography.labelMedium,
                                color = IOSRedDark,
                            )
                        } else {
                            Text(
                                text = "${numberMeta.regionCode} • ${numberMeta.numberTypeLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (spamInsight != null && spamInsight.score >= 65 && matchedContacts.isEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = "Spam risk",
                                    tint = IOSAmberWarm,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${spamInsight.score}% ${spamInsight.category}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IOSAmberWarm,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Live T9 Matches OR "Add to Contacts" OR 90-day Frequently Called suggestions
                Box(
                    modifier = Modifier.heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (digits.isEmpty() && frequentlyCalled.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            modifier = Modifier.testTag("keypad_frequent_strip"),
                        ) {
                            items(frequentlyCalled, key = { it.normalizedNumber }) { freq ->
                                LiquidGlassCard(
                                    cornerRadius = 30.dp,
                                    pressedScale = 0.94f,
                                    onClick = { onCallClick(freq.phoneNumber, freq.contact) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        ContactAvatar(
                                            initials = freq.contact?.initials ?: freq.displayName.take(2).uppercase(),
                                            gradientIndex = freq.contact?.avatarGradientIndex ?: freq.normalizedNumber.hashCode(),
                                            photoUri = freq.contact?.photoUri,
                                            size = 22.dp,
                                            fontSize = 9.sp,
                                        )
                                        Text(
                                            text = freq.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${freq.callCount}×",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = digits.isNotEmpty(),
                        enter = fadeIn() + scaleIn(initialScale = 0.92f),
                        exit = fadeOut() + scaleOut(targetScale = 0.92f),
                    ) {
                        if (matchedContacts.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp),
                            ) {
                                items(matchedContacts, key = { it.id }) { match ->
                                    LiquidGlassCard(
                                        cornerRadius = 30.dp,
                                        pressedScale = 0.94f,
                                        onClick = { onCallClick(match.phoneNumber, match) },
                                        modifier = Modifier.testTag("keypad_match_pill_${match.id}"),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            ContactAvatar(
                                                initials = match.initials,
                                                gradientIndex = match.avatarGradientIndex,
                                                photoUri = match.photoUri,
                                                size = 24.dp,
                                                fontSize = 10.sp,
                                            )
                                            Text(
                                                text = match.fullName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = match.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        } else if (!numberMeta.isEmergency && !numberMeta.isUssdOrMmi) {
                            val addInteraction = remember { MutableInteractionSource() }
                            val addScale = rememberJellyPressScale(addInteraction, pressedScale = 0.92f)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .graphicsLayer {
                                        scaleX = addScale
                                        scaleY = addScale
                                    }
                                    .clip(RoundedCornerShape(24.dp))
                                    .clickable(
                                        interactionSource = addInteraction,
                                        indication = ripple(bounded = true),
                                        onClick = { onAddNumberClick(digits) },
                                    )
                                    .padding(horizontal = 16.dp, vertical = 10.dp)
                                    .testTag("keypad_add_number_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_add_to_contacts),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.24f))

            // 3x4 Round Frosted Glass Keys (82dp)
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                keypadRows.forEach { row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        row.forEach { keySpec ->
                            val longPressAction: (() -> Unit)? = when (keySpec.digit) {
                                "0" -> onZeroLongPress
                                "1" -> onOneLongPressVoicemail
                                "2", "3", "4", "5", "6", "7", "8", "9" -> {
                                    { onSpeedDialLongPress(keySpec.digit.toInt()) }
                                }
                                else -> null
                            }
                            KeypadGlassKey(
                                digit = keySpec.digit,
                                letters = keySpec.letters,
                                onClick = { onDigitPress(keySpec.digit) },
                                onLongClick = longPressAction,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Dual-SIM Selector + Hide Caller ID Capsule above Call Button
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    pressedScale = 0.92f,
                    onClick = onCycleSim,
                    modifier = Modifier.testTag("keypad_sim_selector"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isDark) Color.White.copy(alpha = 0.22f)
                                    else Color.Black.copy(alpha = 0.10f)
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${activeSim.slotIndex + 1}",
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "${activeSim.displayName} • ${activeSim.carrierName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    pressedScale = 0.92f,
                    onClick = onToggleHideCallerId,
                    modifier = Modifier.testTag("keypad_hide_id_toggle"),
                ) {
                    Row(
                        modifier = Modifier
                            .background(
                                if (hideCallerIdNextCall) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VisibilityOff,
                            contentDescription = "Hide My Number",
                            tint = if (hideCallerIdNextCall) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = if (hideCallerIdNextCall) "Hidden ($hideCallerIdPrefix)" else "Hide ID",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hideCallerIdNextCall) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (hideCallerIdNextCall) {
                Text(
                    text = "Next call dials $hideCallerIdPrefix prefix (depends on carrier support)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Green (or Emergency Red) 82dp Call Button with Soft Glow + Conditional Backspace
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.size(82.dp))

                val callInteraction = remember { MutableInteractionSource() }
                val callScale = rememberJellyPressScale(
                    interactionSource = callInteraction,
                    pressedScale = 0.92f,
                    dampingRatio = 0.45f,
                )
                val callStart = when {
                    numberMeta.isEmergency -> IOSRedDark
                    isDark -> IOSGreenDark
                    else -> IOSGreenLight
                }
                val callEnd = when {
                    numberMeta.isEmergency -> Color(0xFFD9241B)
                    isDark -> Color(0xFF20B94D)
                    else -> Color(0xFF26AD47)
                }
                val callShape = RoundedCornerShape(41.dp)

                Box(
                    modifier = Modifier.size(98.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    callStart.copy(alpha = if (isDark) 0.42f else 0.30f),
                                    Color.Transparent,
                                )
                            ),
                            radius = size.minDimension / 2f,
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(82.dp)
                            .graphicsLayer {
                                scaleX = callScale
                                scaleY = callScale
                            }
                            .shadow(
                                elevation = 18.dp,
                                shape = callShape,
                                ambientColor = callStart.copy(alpha = 0.45f),
                                spotColor = callStart.copy(alpha = 0.55f),
                            )
                            .clip(callShape)
                            .background(Brush.verticalGradient(listOf(callStart, callEnd)))
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                                )
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.70f),
                                        Color.White.copy(alpha = 0.14f),
                                    )
                                ),
                                shape = callShape,
                            )
                            .combinedClickable(
                                interactionSource = callInteraction,
                                indication = ripple(bounded = true, color = Color.White),
                                onClick = {
                                    if (digits.isNotEmpty()) {
                                        val exactMatch = matchedContacts.firstOrNull {
                                            PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) ==
                                                PhoneNumberHelper.normalizeComparableDigits(digits)
                                        }
                                        onCallClick(digits, exactMatch)
                                    }
                                },
                            )
                            .testTag("keypad_call_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (numberMeta.isEmergency) Icons.Filled.LocalHospital else Icons.Filled.Call,
                            contentDescription = if (numberMeta.isEmergency) {
                                stringResource(R.string.action_emergency)
                            } else {
                                stringResource(R.string.action_call)
                            },
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier.size(82.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = digits.isNotEmpty(),
                        enter = fadeIn() + scaleIn(initialScale = 0.78f),
                        exit = fadeOut() + scaleOut(targetScale = 0.78f),
                    ) {
                        LiquidGlassCard(
                            cornerRadius = 34.dp,
                            pressedScale = 0.92f,
                            onClick = onBackspace,
                            onLongClick = onClearAll,
                            modifier = Modifier
                                .size(62.dp)
                                .testTag("keypad_backspace_button"),
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = stringResource(R.string.action_delete_digit),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.20f))
        }
    }
}

@Composable
private fun KeypadGlassKey(
    digit: String,
    letters: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    LiquidGlassCard(
        cornerRadius = 41.dp,
        shadowElevation = 16.dp,
        pressedScale = 0.92f,
        brightenOnPress = true,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier
            .size(82.dp)
            .testTag("keypad_key_$digit"),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = digit,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Light,
                fontSize = if (digit == "*") 36.sp else 32.sp,
                lineHeight = 34.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (letters == "VM") {
                Icon(
                    imageVector = Icons.Filled.Voicemail,
                    contentDescription = "Voicemail",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(13.dp),
                )
            } else if (letters.isNotEmpty()) {
                Text(
                    text = letters,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    letterSpacing = 1.8.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
