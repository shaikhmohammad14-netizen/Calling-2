package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.local.AiSpamMode
import com.example.data.local.CallScreenStyle
import com.example.data.local.ContactNameOrder
import com.example.data.local.DialerSettings
import com.example.data.local.IconPackOption
import com.example.data.local.IconStyleOption
import com.example.data.local.ThemeMode
import com.example.data.local.ThemeScheduleMode
import com.example.data.local.UiDensityOption
import com.example.data.local.formatMinutesAsClock
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.SpamLogEntity
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSRedDark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.util.LocalCrashLogger
import com.example.util.RoleAndSystemHelper

private val supportedLanguages = listOf(
    "" to "System",
    "en" to "English",
    "es" to "Español",
    "fr" to "Français",
    "ar" to "العربية",
    "hi" to "हिन्दी",
)

@Composable
fun SettingsScreen(
    settings: DialerSettings,
    blockedRules: List<BlockedRuleEntity>,
    spamLogs: List<SpamLogEntity>,
    onBack: () -> Unit,
    onUpdateSettings: ((DialerSettings) -> DialerSettings) -> Unit,
    onAddBlockRule: (pattern: String, label: String, reason: String) -> Unit,
    onDeleteBlockRule: (Long) -> Unit,
    onClearSpamLogs: () -> Unit,
    onExportAllVcf: () -> Unit,
    onImportVcfText: (String) -> Unit,
    onScanDuplicates: () -> Unit,
    onExportBackupJson: () -> Unit,
    onRestoreBackupJson: (String) -> Unit,
    onClearAllData: () -> Unit,
    onRequestRoleIntent: (Intent) -> Unit,
    onNotify: (String) -> Unit,
    onOpenHealthCheck: () -> Unit = {},
    onImportSystemBlocked: () -> Unit = {},
    onExportBlockedRules: () -> Unit = {},
    onOpenMedicalId: () -> Unit = {},
    onOpenEncryptedBackup: () -> Unit = {},
    onPickBackupToPreview: ((String) -> Unit)? = null,
    onCheckBirthdaysNow: () -> Unit = {},
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val isDefaultDialer = remember(context) { RoleAndSystemHelper.isDefaultDialer(context) }
    val isScreeningHeld = remember(context) { RoleAndSystemHelper.isCallScreeningRoleHeld(context) }
    val canUseBiometric = remember(context) { RoleAndSystemHelper.canUseBiometrics(context) }

    var showAddRuleDialog by remember { mutableStateOf(false) }
    var showQuickReplyDialog by remember { mutableStateOf(false) }
    var showCrashLogDialog by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var crashLogPreview by remember { mutableStateOf("") }

    val vcfPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { text ->
                if (text.isNotBlank()) onImportVcfText(text) else onNotify("Selected vCard file is empty")
            }.onFailure { onNotify("Unable to read vCard file") }
        }
    }

    val backupPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.onSuccess { text ->
                if (text.isNotBlank()) {
                    if (onPickBackupToPreview != null) {
                        onPickBackupToPreview(text)
                    } else {
                        onRestoreBackupJson(text)
                    }
                } else {
                    onNotify("Selected backup file is empty")
                }
            }.onFailure { onNotify("Unable to read backup file") }
        }
    }

    LiquidBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "settings_topbar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("settings_back_button"),
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.action_back),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.title_settings),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }

                // 1. APPEARANCE
                item(key = "sec_appearance") { SettingsSectionHeader("Appearance") }
                item(key = "card_appearance") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("Theme Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    GlassChoiceChip(
                                        label = mode.label,
                                        selected = settings.themeMode == mode,
                                        onClick = { onUpdateSettings { it.copy(themeMode = mode, themeScheduleMode = ThemeScheduleMode.OFF) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text("Auto-Dark Schedule", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeScheduleMode.entries.forEach { sched ->
                                    GlassChoiceChip(
                                        label = sched.label,
                                        selected = settings.themeScheduleMode == sched,
                                        onClick = { onUpdateSettings { it.copy(themeScheduleMode = sched) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            if (settings.themeScheduleMode == ThemeScheduleMode.CUSTOM) {
                                TimeWindowRow(
                                    label = "Dark Starts",
                                    minutesOfDay = settings.darkScheduleStartMinutes,
                                    onDeltaMinutes = { delta ->
                                        onUpdateSettings {
                                            it.copy(darkScheduleStartMinutes = (it.darkScheduleStartMinutes + delta + 1440) % 1440)
                                        }
                                    },
                                )
                                TimeWindowRow(
                                    label = "Dark Ends",
                                    minutesOfDay = settings.darkScheduleEndMinutes,
                                    onDeltaMinutes = { delta ->
                                        onUpdateSettings {
                                            it.copy(darkScheduleEndMinutes = (it.darkScheduleEndMinutes + delta + 1440) % 1440)
                                        }
                                    },
                                )
                            }

                            Text("Accent Tint", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(AccentTheme.entries) { accent ->
                                    val swatchColor = if (isDark) accent.darkColor else accent.lightColor
                                    val selected = settings.accentTheme == accent
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(swatchColor)
                                            .border(
                                                width = if (selected) 3.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.4f),
                                                shape = CircleShape,
                                            )
                                            .clickable { onUpdateSettings { it.copy(accentTheme = accent) } },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(Icons.Filled.Check, contentDescription = accent.label, tint = Color.White, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onUpdateSettings { it.copy(perTabAccents = !it.perTabAccents) } },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text("Per-Tab Accent Tints", style = MaterialTheme.typography.titleSmall)
                                    Text("Custom color per tab (Favorites, Recents, Contacts, Keypad)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(
                                    checked = settings.perTabAccents,
                                    onCheckedChange = { v -> onUpdateSettings { it.copy(perTabAccents = v) } },
                                )
                            }

                            if (settings.perTabAccents) {
                                TabAccentPickerRow("Favorites", settings.favoritesAccent, isDark) { a ->
                                    onUpdateSettings { it.copy(favoritesAccent = a) }
                                }
                                TabAccentPickerRow("Recents", settings.recentsAccent, isDark) { a ->
                                    onUpdateSettings { it.copy(recentsAccent = a) }
                                }
                                TabAccentPickerRow("Contacts", settings.contactsAccent, isDark) { a ->
                                    onUpdateSettings { it.copy(contactsAccent = a) }
                                }
                                TabAccentPickerRow("Keypad", settings.keypadAccent, isDark) { a ->
                                    onUpdateSettings { it.copy(keypadAccent = a) }
                                }
                            }

                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Glass Specular Intensity", style = MaterialTheme.typography.bodyMedium)
                                    Text("${(settings.glassIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                }
                                Slider(
                                    value = settings.glassIntensity,
                                    onValueChange = { v -> onUpdateSettings { it.copy(glassIntensity = v) } },
                                    valueRange = 0.5f..1.3f,
                                )
                            }
                            Text("Icon Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconStyleOption.entries.forEach { opt ->
                                    GlassChoiceChip(
                                        label = opt.label,
                                        selected = settings.iconStyle == opt,
                                        onClick = { onUpdateSettings { it.copy(iconStyle = opt) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text("Icon Pack", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconPackOption.entries.forEach { pack ->
                                    GlassChoiceChip(
                                        label = pack.label,
                                        selected = settings.iconPack == pack,
                                        onClick = { onUpdateSettings { it.copy(iconPack = pack) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text("Layout Density", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                UiDensityOption.entries.forEach { densityOpt ->
                                    GlassChoiceChip(
                                        label = densityOpt.label,
                                        selected = settings.uiDensity == densityOpt,
                                        onClick = { onUpdateSettings { it.copy(uiDensity = densityOpt) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            Text("In-Call Poster Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CallScreenStyle.entries.forEach { style ->
                                    GlassChoiceChip(
                                        label = style.label,
                                        selected = settings.callScreenStyle == style,
                                        onClick = { onUpdateSettings { it.copy(callScreenStyle = style) } },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. CALLS
                item(key = "sec_calls") { SettingsSectionHeader("Calls & Audio") }
                item(key = "card_calls") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Default Calling SIM", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(-1 to "Always Ask", 0 to "SIM 1", 1 to "SIM 2").forEach { (slot, label) ->
                                        GlassChoiceChip(
                                            label = label,
                                            selected = settings.defaultSimSlot == slot,
                                            onClick = { onUpdateSettings { it.copy(defaultSimSlot = slot) } },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Keypad Dial Tones", "Play DTMF touch feedback tones", settings.dtmfTonesEnabled) { v ->
                                onUpdateSettings { it.copy(dtmfTonesEnabled = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Haptic Touch Feedback", "Spring click vibration across controls", settings.hapticsEnabled) { v ->
                                onUpdateSettings { it.copy(hapticsEnabled = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Vibrate on Connect", "Gentle pulse when remote side answers", settings.vibrateOnConnect) { v ->
                                onUpdateSettings { it.copy(vibrateOnConnect = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Flash on Ring", "Pulse rear camera torch on incoming calls", settings.flashOnRing) { v ->
                                onUpdateSettings { it.copy(flashOnRing = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Pocket Proximity Dimming", "Turn off screen near ear during calls", settings.pocketMode) { v ->
                                onUpdateSettings { it.copy(pocketMode = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Increasing Ring Volume", "Gradually raise incoming ringtone volume", settings.increasingRingVolume) { v ->
                                onUpdateSettings { it.copy(increasingRingVolume = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Announce Caller Name", "Speak caller name via Text-to-Speech while ringing (respects Silent/Headset)", settings.announceCallerName) { v ->
                                onUpdateSettings { it.copy(announceCallerName = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Flip to Silence Ringer", "Turning the phone face down silences incoming ring", settings.flipToSilence) { v ->
                                onUpdateSettings { it.copy(flipToSilence = v) }
                            }
                            InsetSettingsDivider()
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Hide Caller ID Prefix (Carrier Code)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("*31#", "#31#", "*67").forEach { code ->
                                        GlassChoiceChip(
                                            label = code,
                                            selected = settings.hideCallerIdPrefix == code,
                                            onClick = { onUpdateSettings { it.copy(hideCallerIdPrefix = code) } },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Auto-Answer on Headset", "Answer calls after delay with Bluetooth wired audio", settings.autoAnswerHeadset) { v ->
                                onUpdateSettings { it.copy(autoAnswerHeadset = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Post-Call Summary Card", "Show call duration, quick note & callback card", settings.showPostCallScreen) { v ->
                                onUpdateSettings { it.copy(showPostCallScreen = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Redial When Free", "Enable WorkManager auto-redial option on failed or busy calls", settings.redialWhenFreeEnabled) { v ->
                                onUpdateSettings { it.copy(redialWhenFreeEnabled = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Birthday & Anniversary Alerts", "Notify in the morning when saved contacts celebrate today", settings.birthdayNotificationsEnabled) { v ->
                                onUpdateSettings { it.copy(birthdayNotificationsEnabled = v) }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Check Today's Birthdays", "Scan saved birthdays & anniversaries now", Icons.Filled.Cake, onClick = onCheckBirthdaysNow)
                            InsetSettingsDivider()
                            SettingsActionRow("Medical ID & Emergency Info", "Open system Emergency Medical Info or ICE quick-dial sheet", Icons.Filled.LocalHospital, onClick = onOpenMedicalId)
                            InsetSettingsDivider()
                            SettingsSwitchRow("Auto-Reply on Decline", "Prompt SMS quick reply when rejecting a call", settings.autoReplyOnDecline) { v ->
                                onUpdateSettings { it.copy(autoReplyOnDecline = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow(
                                "Call Recording Consent Notice",
                                "Required disclosure: Android restricts third-party call audio capture on most devices; keep disabled unless permitted locally.",
                                settings.callRecordingConsent,
                            ) { v ->
                                onUpdateSettings { it.copy(callRecordingConsent = v) }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Edit Quick Reply Messages", settings.quickReply1, Icons.Filled.PhoneAndroid) {
                                showQuickReplyDialog = true
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Carrier & Forwarding Settings", "Open system SIM, call waiting & forwarding", Icons.Filled.PhoneAndroid) {
                                if (!RoleAndSystemHelper.openCarrierCallSettings(context)) {
                                    onNotify("Carrier call settings unavailable on this device")
                                }
                            }
                        }
                    }
                }

                // 3. BLOCK & SPAM
                item(key = "sec_spam") { SettingsSectionHeader("Block & Spam Protection") }
                item(key = "card_spam") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            SettingsActionRow(
                                title = "Call Screening Role",
                                subtitle = if (isScreeningHeld) "Active — iCall 27 screens incoming calls" else "Tap to grant Call Screening role",
                                icon = Icons.Filled.Shield,
                            ) {
                                val roleIntent = RoleAndSystemHelper.buildCallScreeningRoleIntent(context)
                                if (roleIntent != null) onRequestRoleIntent(roleIntent) else onNotify("Call screening already active or unsupported")
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Block Unknown Callers", "Silence numbers not saved in your Contacts", settings.blockUnknownCallers) { v ->
                                onUpdateSettings { it.copy(blockUnknownCallers = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Favorites-Only Quiet Mode", "Silence incoming rings from non-favorites", settings.dndFavoritesOnly) { v ->
                                onUpdateSettings { it.copy(dndFavoritesOnly = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Scheduled Quiet Hours (DND)", "During this window, only Favorites & emergency numbers ring", settings.dndScheduleEnabled) { v ->
                                onUpdateSettings { it.copy(dndScheduleEnabled = v) }
                            }
                            if (settings.dndScheduleEnabled) {
                                Column(Modifier.padding(horizontal = 18.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TimeWindowRow(
                                        label = "Quiet Starts",
                                        minutesOfDay = settings.dndStartMinutes,
                                        onDeltaMinutes = { delta ->
                                            onUpdateSettings { it.copy(dndStartMinutes = (it.dndStartMinutes + delta + 1440) % 1440) }
                                        },
                                    )
                                    TimeWindowRow(
                                        label = "Quiet Ends",
                                        minutesOfDay = settings.dndEndMinutes,
                                        onDeltaMinutes = { delta ->
                                            onUpdateSettings { it.copy(dndEndMinutes = (it.dndEndMinutes + delta + 1440) % 1440) }
                                        },
                                    )
                                }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Screened Call Notifications", "Post a silent summary when a spam call is blocked", settings.screenedNotificationSummary) { v ->
                                onUpdateSettings { it.copy(screenedNotificationSummary = v) }
                            }
                            InsetSettingsDivider()
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AI Spam Detection Mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(AiSpamMode.entries) { mode ->
                                        GlassChoiceChip(
                                            label = mode.label,
                                            selected = settings.aiSpamMode == mode,
                                            onClick = { onUpdateSettings { it.copy(aiSpamMode = mode) } },
                                        )
                                    }
                                }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Import Android Block List", "Sync numbers from system BlockedNumberContract (requires Default Dialer)", Icons.Filled.Block, onClick = onImportSystemBlocked)
                            InsetSettingsDivider()
                            SettingsActionRow("Export Block Rules (.json)", "Share your block list and reasons", Icons.Filled.Backup, onClick = onExportBlockedRules)
                            InsetSettingsDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Blocked Rules (${blockedRules.size})", style = MaterialTheme.typography.titleSmall)
                                TextButton(onClick = { showAddRuleDialog = true }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Rule")
                                }
                            }
                            blockedRules.forEach { rule ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = IOSRedDark, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(rule.pattern, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        val desc = listOf(rule.label, rule.reason).filter { it.isNotBlank() }.joinToString(" • ")
                                        Text(desc.ifBlank { "Blocked rule" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    TextButton(onClick = { onDeleteBlockRule(rule.id) }) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete block rule", tint = IOSRedDark)
                                    }
                                }
                            }
                            if (spamLogs.isNotEmpty()) {
                                InsetSettingsDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("Recent Spam Logs (${spamLogs.size})", style = MaterialTheme.typography.titleSmall)
                                    TextButton(onClick = onClearSpamLogs) { Text("Clear") }
                                }
                                spamLogs.take(5).forEach { log ->
                                    Text(
                                        text = "${log.phoneNumber} • ${log.category} (${log.score}%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 3.dp),
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }

                // 4. CONTACTS & STORAGE
                item(key = "sec_contacts") { SettingsSectionHeader("Contacts & Portability") }
                item(key = "card_contacts") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Display & Sort Order", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ContactNameOrder.entries.forEach { order ->
                                        GlassChoiceChip(
                                            label = order.label,
                                            selected = settings.sortOrder == order,
                                            onClick = { onUpdateSettings { it.copy(sortOrder = order, displayOrder = order) } },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Export All Contacts (.vcf)", "Share a standard vCard 3.0 file", Icons.Filled.Backup, onClick = onExportAllVcf)
                            InsetSettingsDivider()
                            SettingsActionRow("Import Contacts (.vcf)", "Load contacts from a vCard file", Icons.Filled.Backup) {
                                vcfPickerLauncher.launch(arrayOf("text/x-vcard", "text/vcard", "*/*"))
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Scan Duplicate Contacts", "Find matching numbers to merge", Icons.Filled.PhoneAndroid) {
                                onScanDuplicates()
                            }
                        }
                    }
                }

                // 5. PRIVACY & SECURITY
                item(key = "sec_privacy") { SettingsSectionHeader("Privacy & Security") }
                item(key = "card_privacy") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            SettingsSwitchRow("Online AI Caller & Script Intelligence", "Off by default. Sends only redacted query snippets to Gemini via Firebase AI Logic.", settings.aiOnlineOptIn) { v ->
                                onUpdateSettings { it.copy(aiOnlineOptIn = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Online Reverse Spam Lookup", "Off by default. Allow cloud AI check for unknown callers.", settings.reverseLookupOptIn) { v ->
                                onUpdateSettings { it.copy(reverseLookupOptIn = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("On-Call AI Transcription", "Off by default. Enable live caption helper only with caller notice.", settings.onCallTranscriptionOptIn) { v ->
                                onUpdateSettings { it.copy(onCallTranscriptionOptIn = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow("Encrypt Sensitive Notes (AES-GCM)", "Protect saved contact & call notes using Android KeyStore", settings.encryptSensitiveNotes) { v ->
                                onUpdateSettings { it.copy(encryptSensitiveNotes = v) }
                            }
                            InsetSettingsDivider()
                            SettingsSwitchRow(
                                "Biometric Lock (Recents & Contacts)",
                                if (canUseBiometric) "Require fingerprint, face, or device PIN on open" else "Biometric/device lock unavailable on this device",
                                settings.biometricLockEnabled,
                            ) { v ->
                                if (!v || canUseBiometric) {
                                    onUpdateSettings { it.copy(biometricLockEnabled = v) }
                                } else {
                                    onNotify("Configure a screen lock or biometric first")
                                }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Diagnostic Crash Log", "Inspect or share redacted local error diagnostics", Icons.Filled.BugReport) {
                                crashLogPreview = LocalCrashLogger.readLogSummary(context)
                                showCrashLogDialog = true
                            }
                            InsetSettingsDivider()
                            SettingsActionRow("Clear All Local Data", "Delete local contacts, call history, rules & settings", Icons.Filled.DeleteForever, tint = IOSRedDark) {
                                showClearAllDialog = true
                            }
                        }
                    }
                }

                // 6. BACKUP & RESTORE + ABOUT
                item(key = "sec_about") { SettingsSectionHeader("Backup, Language & System") }
                item(key = "card_about") {
                    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            SettingsActionRow("Export Backup (.json)", "Save preferences, favorites & block rules", Icons.Filled.Backup, onClick = onExportBackupJson)
                            InsetSettingsDivider()
                            SettingsActionRow("Encrypted Backup (AES-256-GCM)", "Create passphrase-protected backup to share or save", Icons.Filled.Lock, onClick = onOpenEncryptedBackup)
                            InsetSettingsDivider()
                            SettingsActionRow("Restore Backup (.json)", "Import & preview plain or encrypted JSON backup", Icons.Filled.Backup) {
                                backupPickerLauncher.launch(arrayOf("application/json", "*/*"))
                            }
                            InsetSettingsDivider()
                            Column(Modifier.padding(horizontal = 18.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text("App Language", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(supportedLanguages) { (tag, name) ->
                                        GlassChoiceChip(
                                            label = name,
                                            selected = settings.appLanguageTag == tag,
                                            onClick = {
                                                onUpdateSettings { it.copy(appLanguageTag = tag) }
                                                RoleAndSystemHelper.applyAppLanguage(context, tag)
                                            },
                                        )
                                    }
                                }
                            }
                            InsetSettingsDivider()
                            SettingsActionRow(
                                title = "System Health Check & Diagnostics",
                                subtitle = "Live checks for roles, permissions, FSI, battery, SIMs & test tools",
                                icon = Icons.Filled.HealthAndSafety,
                                modifier = Modifier.testTag("settings_health_check_row"),
                                onClick = onOpenHealthCheck,
                            )
                            InsetSettingsDivider()
                            SettingsActionRow(
                                title = "Default Phone App",
                                subtitle = if (isDefaultDialer) "iCall 27 is your default dialer" else "Tap to set iCall 27 as default dialer",
                                icon = Icons.Filled.Lock,
                                tint = if (isDefaultDialer) IOSGreenDark else MaterialTheme.colorScheme.primary,
                            ) {
                                val dialerIntent = RoleAndSystemHelper.buildDefaultDialerRoleIntent(context)
                                if (dialerIntent != null) onRequestRoleIntent(dialerIntent) else onNotify("Already set as default Phone app")
                            }
                            InsetSettingsDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("iCall 27 Version", style = MaterialTheme.typography.bodyMedium)
                                Text("${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRuleDialog) {
        var pattern by remember { mutableStateOf("") }
        var label by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddRuleDialog = false },
            title = { Text("Add Block Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Use exact number or prefix wildcard like 140*", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = pattern, onValueChange = { pattern = it }, label = { Text("Number or Pattern") }, singleLine = true)
                    OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (optional)") }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason (optional)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    enabled = pattern.isNotBlank(),
                    onClick = {
                        onAddBlockRule(pattern.trim(), label.trim(), reason.trim().ifBlank { "Blocked rule" })
                        showAddRuleDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddRuleDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (showQuickReplyDialog) {
        var r1 by remember(settings.quickReply1) { mutableStateOf(settings.quickReply1) }
        var r2 by remember(settings.quickReply2) { mutableStateOf(settings.quickReply2) }
        var r3 by remember(settings.quickReply3) { mutableStateOf(settings.quickReply3) }
        AlertDialog(
            onDismissRequest = { showQuickReplyDialog = false },
            title = { Text("Quick Reply Templates") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = r1, onValueChange = { r1 = it }, label = { Text("Reply 1") })
                    OutlinedTextField(value = r2, onValueChange = { r2 = it }, label = { Text("Reply 2") })
                    OutlinedTextField(value = r3, onValueChange = { r3 = it }, label = { Text("Reply 3") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateSettings { it.copy(quickReply1 = r1.trim(), quickReply2 = r2.trim(), quickReply3 = r3.trim()) }
                    showQuickReplyDialog = false
                }) { Text(stringResource(R.string.action_save)) }
            },
            dismissButton = { TextButton(onClick = { showQuickReplyDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (showCrashLogDialog) {
        AlertDialog(
            onDismissRequest = { showCrashLogDialog = false },
            title = { Text("Diagnostic Log") },
            text = { Text(crashLogPreview, style = MaterialTheme.typography.bodySmall, maxLines = 14, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton(onClick = {
                    LocalCrashLogger.shareCrashLog(context)
                    showCrashLogDialog = false
                }) { Text(stringResource(R.string.action_share)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        LocalCrashLogger.clearLogs(context)
                        crashLogPreview = LocalCrashLogger.readLogSummary(context)
                    }) { Text("Clear") }
                    TextButton(onClick = { showCrashLogDialog = false }) { Text("Close") }
                }
            },
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text("Clear All Local Data?") },
            text = { Text("This deletes all saved contacts, call logs, block rules, spam logs, and preferences stored inside iCall 27.") },
            confirmButton = {
                TextButton(onClick = {
                    onClearAllData()
                    showClearAllDialog = false
                }) { Text("Delete All", color = IOSRedDark) }
            },
            dismissButton = { TextButton(onClick = { showClearAllDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.9.sp,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun InsetSettingsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 18.dp, end = 18.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outline,
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = if (tint == IOSRedDark) IOSRedDark else MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TimeWindowRow(
    label: String,
    minutesOfDay: Int,
    onDeltaMinutes: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GlassChoiceChip(label = "-30m", selected = false, onClick = { onDeltaMinutes(-30) })
            Text(formatMinutesAsClock(minutesOfDay), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            GlassChoiceChip(label = "+30m", selected = false, onClick = { onDeltaMinutes(30) })
        }
    }
}

@Composable
private fun TabAccentPickerRow(
    tabLabel: String,
    selectedAccent: AccentTheme,
    isDark: Boolean,
    onSelect: (AccentTheme) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(tabLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentTheme.entries.forEach { accent ->
                val color = if (isDark) accent.darkColor else accent.lightColor
                val isSelected = selectedAccent == accent
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.White.copy(alpha = 0.4f),
                            shape = CircleShape,
                        )
                        .clickable { onSelect(accent) },
                )
            }
        }
    }
}

@Composable
private fun GlassChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    val bg = if (selected) accent.copy(alpha = 0.22f) else Color.Transparent
    val border = if (selected) accent else MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
