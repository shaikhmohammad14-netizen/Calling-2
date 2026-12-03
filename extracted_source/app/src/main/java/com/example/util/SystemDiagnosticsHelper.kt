package com.example.util

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.local.DialerSettings
import com.example.data.local.DiagnosticsStatus

enum class DiagnosticFixAction {
    NONE,
    REQUEST_DEFAULT_DIALER,
    REQUEST_CALL_SCREENING,
    REQUEST_PERMISSION_NOTIFICATIONS,
    REQUEST_PERMISSION_CONTACTS,
    REQUEST_PERMISSION_CALL_LOG,
    REQUEST_PERMISSION_PHONE,
    REQUEST_PERMISSION_AUDIO,
    OPEN_FULL_SCREEN_INTENT_SETTINGS,
    OPEN_BATTERY_OPTIMIZATION_SETTINGS,
}

data class DiagnosticCheckItem(
    val id: String,
    val title: String,
    val detail: String,
    val isHealthy: Boolean,
    val fixLabel: String? = null,
    val fixAction: DiagnosticFixAction = DiagnosticFixAction.NONE,
)

object SystemDiagnosticsHelper {

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching { pm.isIgnoringBatteryOptimizations(context.packageName) }.getOrDefault(false)
        } else true
    }

    fun isFullScreenIntentAllowed(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return true
        return runCatching { nm.canUseFullScreenIntent() }.getOrDefault(true)
    }

    fun buildBatterySettingsIntent(): Intent {
        return Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildFullScreenIntentSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < 34) return null
        return Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildAppDetailsSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openEmergencyMedicalInfo(context: Context): Boolean {
        val candidates = listOf(
            Intent("android.telephony.action.EMERGENCY_ASSISTANCE"),
            Intent("com.android.emergency.action.EDIT_INFO"),
            Intent("com.android.settings.EMERGENCY_INFO_SETTINGS"),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                val launched = runCatching {
                    context.startActivity(intent)
                    true
                }.getOrDefault(false)
                if (launched) return true
            }
        }
        return false
    }

    fun runDiagnosticsChecks(
        context: Context,
        settings: DialerSettings,
        diagStatus: DiagnosticsStatus,
        isTelecomBound: Boolean,
    ): List<DiagnosticCheckItem> {
        fun permGranted(p: String): Boolean =
            ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED

        val isDefaultDialer = RoleAndSystemHelper.isDefaultDialer(context)
        val isScreeningHeld = RoleAndSystemHelper.isCallScreeningRoleHeld(context)
        val canNotify = NotificationHelper.canPostNotifications(context)
        val hasContacts = permGranted(Manifest.permission.READ_CONTACTS)
        val hasCallLog = permGranted(Manifest.permission.READ_CALL_LOG)
        val hasPhone = permGranted(Manifest.permission.CALL_PHONE) && permGranted(Manifest.permission.READ_PHONE_STATE)
        val hasAudio = permGranted(Manifest.permission.RECORD_AUDIO)
        val fsiAllowed = isFullScreenIntentAllowed(context)
        val batteryUnrestricted = isBatteryOptimizationIgnored(context)
        val sims = RoleAndSystemHelper.getSimSlots(context)

        val simSummary = if (permGranted(Manifest.permission.READ_PHONE_STATE)) {
            "${sims.size} SIM line(s): " + sims.joinToString(", ") { "${it.displayName} (${it.carrierName})" }
        } else {
            "Default placeholders shown — grant Phone permission to inspect hardware SIM labels"
        }

        val lastIncomingLabel = if (diagStatus.lastIncomingCallTimestamp > 0L) {
            PhoneNumberHelper.formatFullTimestamp(diagStatus.lastIncomingCallTimestamp)
        } else {
            "No incoming call handled by iCall 27 yet"
        }

        val spamDetail = if (diagStatus.lastSpamTimestamp > 0L && diagStatus.lastSpamScore >= 0) {
            "Mode: ${settings.aiSpamMode.label} • Last: ${diagStatus.lastSpamScore}% (${diagStatus.lastSpamSource}) — ${diagStatus.lastSpamReason}"
        } else {
            "Mode: ${settings.aiSpamMode.label} • Ready (no evaluations recorded yet)"
        }

        return listOf(
            DiagnosticCheckItem(
                id = "default_dialer",
                title = "Default Phone App Role",
                detail = if (isDefaultDialer) "Held — system calls route through iCall 27" else "Not held — Android routes carrier calls to system dialer",
                isHealthy = isDefaultDialer,
                fixLabel = if (!isDefaultDialer) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_DEFAULT_DIALER,
            ),
            DiagnosticCheckItem(
                id = "call_screening",
                title = "Call Screening Role",
                detail = if (isScreeningHeld) "Held — spam & block rules screen calls before ring" else "Not held — tap Fix to enable automatic call screening",
                isHealthy = isScreeningHeld,
                fixLabel = if (!isScreeningHeld) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_CALL_SCREENING,
            ),
            DiagnosticCheckItem(
                id = "notifications",
                title = "Notifications Permission",
                detail = if (canNotify) "Enabled — missed calls, reminders & alerts active" else "Disabled or blocked by system",
                isHealthy = canNotify,
                fixLabel = if (!canNotify) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_NOTIFICATIONS,
            ),
            DiagnosticCheckItem(
                id = "contacts",
                title = "Contacts Permission",
                detail = if (hasContacts) "Granted — Contacts, T9 & Birthday sync enabled" else "Denied — local-only contacts active",
                isHealthy = hasContacts,
                fixLabel = if (!hasContacts) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_CONTACTS,
            ),
            DiagnosticCheckItem(
                id = "call_log",
                title = "Call Log Permission",
                detail = if (hasCallLog) "Granted — Recents sync & 90-day stats enabled" else "Denied — system call log cannot sync",
                isHealthy = hasCallLog,
                fixLabel = if (!hasCallLog) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_CALL_LOG,
            ),
            DiagnosticCheckItem(
                id = "phone",
                title = "Phone & SIM Permission",
                detail = if (hasPhone) "Granted — direct dialing & SIM detection active" else "Missing CALL_PHONE or READ_PHONE_STATE",
                isHealthy = hasPhone,
                fixLabel = if (!hasPhone) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_PHONE,
            ),
            DiagnosticCheckItem(
                id = "mic",
                title = "Microphone Permission",
                detail = if (hasAudio) "Granted — audio & call notes features available" else "Not granted",
                isHealthy = hasAudio,
                fixLabel = if (!hasAudio) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_AUDIO,
            ),
            DiagnosticCheckItem(
                id = "fsi",
                title = "Full-Screen Intent (Android 14+)",
                detail = if (fsiAllowed) "Allowed — incoming call UI wakes lock screen" else "Restricted — lock-screen incoming UI may be heads-up only",
                isHealthy = fsiAllowed,
                fixLabel = if (!fsiAllowed) "Fix" else null,
                fixAction = DiagnosticFixAction.OPEN_FULL_SCREEN_INTENT_SETTINGS,
            ),
            DiagnosticCheckItem(
                id = "battery",
                title = "Battery Optimization",
                detail = if (batteryUnrestricted) "Unrestricted — background call screening stays responsive" else "Optimized — OEM battery saver may delay call screening",
                isHealthy = batteryUnrestricted,
                fixLabel = if (!batteryUnrestricted) "Fix" else null,
                fixAction = DiagnosticFixAction.OPEN_BATTERY_OPTIMIZATION_SETTINGS,
            ),
            DiagnosticCheckItem(
                id = "sim_info",
                title = "Detected SIM Lines",
                detail = simSummary,
                isHealthy = permGranted(Manifest.permission.READ_PHONE_STATE),
                fixLabel = if (!permGranted(Manifest.permission.READ_PHONE_STATE)) "Fix" else null,
                fixAction = DiagnosticFixAction.REQUEST_PERMISSION_PHONE,
            ),
            DiagnosticCheckItem(
                id = "telecom_bound",
                title = "Telecom InCallService Status",
                detail = if (isTelecomBound) "Bound to system Telecom call session" else "Idle (binds automatically during an active carrier call when Default Dialer)",
                isHealthy = isTelecomBound || isDefaultDialer,
                fixLabel = if (!isDefaultDialer) "Fix" else null,
                fixAction = if (!isDefaultDialer) DiagnosticFixAction.REQUEST_DEFAULT_DIALER else DiagnosticFixAction.NONE,
            ),
            DiagnosticCheckItem(
                id = "last_incoming",
                title = "Last Incoming Call Received",
                detail = lastIncomingLabel,
                isHealthy = diagStatus.lastIncomingCallTimestamp > 0L,
            ),
            DiagnosticCheckItem(
                id = "spam_engine",
                title = "Spam Engine & Last Result",
                detail = spamDetail,
                isHealthy = settings.aiSpamMode != com.example.data.local.AiSpamMode.OFF,
            ),
        )
    }
}
