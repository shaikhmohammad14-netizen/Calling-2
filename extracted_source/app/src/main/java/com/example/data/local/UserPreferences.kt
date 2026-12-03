package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AccentTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class ThemeScheduleMode(val label: String) {
    OFF("Manual"),
    SUNSET("Sunset–Sunrise"),
    CUSTOM("Custom"),
}

enum class AiSpamMode(val label: String) {
    OFF("Off"),
    ON_DEVICE("On-Device"),
    ONLINE("Online AI"),
    HYBRID("Hybrid"),
}

enum class CallScreenStyle(val label: String) {
    POSTER("Blurred Poster"),
    MINIMAL("Pure Glass"),
}

enum class IconStyleOption(val label: String) {
    LIQUID("Liquid Glass"),
    MONOCHROME("Monochrome"),
}

enum class IconPackOption(val label: String) {
    OUTLINE("Outline"),
    FILLED("Filled"),
    DUOTONE("Duotone"),
}

enum class UiDensityOption(val label: String) {
    COMFORTABLE("Comfortable"),
    COMPACT("Compact"),
}

enum class ContactNameOrder(val label: String) {
    FIRST_LAST("First Last"),
    LAST_FIRST("Last, First"),
}

data class DiagnosticsStatus(
    val lastIncomingCallTimestamp: Long = 0L,
    val lastSpamScore: Int = -1,
    val lastSpamReason: String = "",
    val lastSpamSource: String = "",
    val lastSpamTimestamp: Long = 0L,
)

data class DialerSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeScheduleMode: ThemeScheduleMode = ThemeScheduleMode.OFF,
    val darkScheduleStartMinutes: Int = 18 * 60 + 30,
    val darkScheduleEndMinutes: Int = 6 * 60 + 30,
    val accentTheme: AccentTheme = AccentTheme.BLUE,
    val perTabAccents: Boolean = false,
    val favoritesAccent: AccentTheme = AccentTheme.AMBER,
    val recentsAccent: AccentTheme = AccentTheme.BLUE,
    val contactsAccent: AccentTheme = AccentTheme.TEAL,
    val keypadAccent: AccentTheme = AccentTheme.GREEN,
    val glassIntensity: Float = 1.0f,
    val iconStyle: IconStyleOption = IconStyleOption.LIQUID,
    val iconPack: IconPackOption = IconPackOption.OUTLINE,
    val uiDensity: UiDensityOption = UiDensityOption.COMFORTABLE,
    val callScreenStyle: CallScreenStyle = CallScreenStyle.POSTER,
    val dtmfTonesEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val defaultSimSlot: Int = 0, // -1 = Always Ask, 0 = Primary, 1 = Secondary
    val quickReply1: String = "Sorry, I can't talk right now.",
    val quickReply2: String = "I'll call you right back.",
    val quickReply3: String = "In a meeting — text me?",
    val autoReplyOnDecline: Boolean = false,
    val callRecordingConsent: Boolean = false,
    val autoAnswerHeadset: Boolean = false,
    val vibrateOnConnect: Boolean = true,
    val flashOnRing: Boolean = false,
    val pocketMode: Boolean = true,
    val increasingRingVolume: Boolean = false,
    val announceCallerName: Boolean = false,
    val flipToSilence: Boolean = true,
    val hideCallerIdNextCall: Boolean = false,
    val hideCallerIdPrefix: String = "*31#",
    val showPostCallScreen: Boolean = true,
    val redialWhenFreeEnabled: Boolean = false,
    val birthdayNotificationsEnabled: Boolean = true,
    val blockUnknownCallers: Boolean = false,
    val aiSpamMode: AiSpamMode = AiSpamMode.ON_DEVICE,
    val dndFavoritesOnly: Boolean = false,
    val dndScheduleEnabled: Boolean = false,
    val dndStartMinutes: Int = 22 * 60,
    val dndEndMinutes: Int = 7 * 60,
    val screenedNotificationSummary: Boolean = true,
    val displayOrder: ContactNameOrder = ContactNameOrder.FIRST_LAST,
    val sortOrder: ContactNameOrder = ContactNameOrder.FIRST_LAST,
    // Privacy: all online features OFF until user opts in
    val aiOnlineOptIn: Boolean = false,
    val reverseLookupOptIn: Boolean = false,
    val googleSyncOptIn: Boolean = false,
    val onCallTranscriptionOptIn: Boolean = false,
    val encryptSensitiveNotes: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val appLanguageTag: String = "",
    val hasCompletedOnboarding: Boolean = false,
) {
    fun resolveAccentForTab(tabIndex: Int): AccentTheme {
        if (!perTabAccents) return accentTheme
        return when (tabIndex) {
            0 -> favoritesAccent
            1 -> recentsAccent
            2 -> contactsAccent
            else -> keypadAccent
        }
    }
}

fun isMinutesWindowActive(
    currentMinutesOfDay: Int,
    startMinutes: Int,
    endMinutes: Int,
): Boolean {
    if (startMinutes == endMinutes) return true
    return if (startMinutes < endMinutes) {
        currentMinutesOfDay in startMinutes until endMinutes
    } else {
        currentMinutesOfDay >= startMinutes || currentMinutesOfDay < endMinutes
    }
}

fun currentMinutesOfDay(calendar: Calendar = Calendar.getInstance()): Int =
    calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

fun resolveIsDarkTheme(
    settings: DialerSettings,
    systemInDarkTheme: Boolean,
    nowMinutes: Int = currentMinutesOfDay(),
): Boolean {
    return when (settings.themeScheduleMode) {
        ThemeScheduleMode.SUNSET -> isMinutesWindowActive(nowMinutes, 18 * 60 + 30, 6 * 60 + 30)
        ThemeScheduleMode.CUSTOM -> isMinutesWindowActive(
            nowMinutes,
            settings.darkScheduleStartMinutes,
            settings.darkScheduleEndMinutes,
        )
        ThemeScheduleMode.OFF -> when (settings.themeMode) {
            ThemeMode.SYSTEM -> systemInDarkTheme
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    }
}

fun formatMinutesAsClock(totalMinutes: Int): String {
    val clamped = ((totalMinutes % 1440) + 1440) % 1440
    val hrs = clamped / 60
    val mins = clamped % 60
    val amPm = if (hrs < 12) "AM" else "PM"
    val h12 = when {
        hrs == 0 -> 12
        hrs > 12 -> hrs - 12
        else -> hrs
    }
    return "%d:%02d %s".format(h12, mins, amPm)
}

private val Context.dataStore by preferencesDataStore(name = "icall27_prefs")

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_SCHEDULE_MODE = stringPreferencesKey("theme_schedule_mode")
        val DARK_START_MIN = intPreferencesKey("dark_start_min")
        val DARK_END_MIN = intPreferencesKey("dark_end_min")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val PER_TAB_ACCENTS = booleanPreferencesKey("per_tab_accents")
        val FAVORITES_ACCENT = stringPreferencesKey("favorites_accent")
        val RECENTS_ACCENT = stringPreferencesKey("recents_accent")
        val CONTACTS_ACCENT = stringPreferencesKey("contacts_accent")
        val KEYPAD_ACCENT = stringPreferencesKey("keypad_accent")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val ICON_STYLE = stringPreferencesKey("icon_style")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val UI_DENSITY = stringPreferencesKey("ui_density")
        val CALL_SCREEN_STYLE = stringPreferencesKey("call_screen_style")
        val DTMF_TONES = booleanPreferencesKey("dtmf_tones")
        val HAPTICS = booleanPreferencesKey("haptics")
        val DEFAULT_SIM = intPreferencesKey("default_sim")
        val QUICK_REPLY_1 = stringPreferencesKey("quick_reply_1")
        val QUICK_REPLY_2 = stringPreferencesKey("quick_reply_2")
        val QUICK_REPLY_3 = stringPreferencesKey("quick_reply_3")
        val AUTO_REPLY_DECLINE = booleanPreferencesKey("auto_reply_decline")
        val CALL_RECORDING_CONSENT = booleanPreferencesKey("call_recording_consent")
        val AUTO_ANSWER_HEADSET = booleanPreferencesKey("auto_answer_headset")
        val VIBRATE_ON_CONNECT = booleanPreferencesKey("vibrate_on_connect")
        val FLASH_ON_RING = booleanPreferencesKey("flash_on_ring")
        val POCKET_MODE = booleanPreferencesKey("pocket_mode")
        val INCREASING_RING = booleanPreferencesKey("increasing_ring")
        val ANNOUNCE_CALLER_NAME = booleanPreferencesKey("announce_caller_name")
        val FLIP_TO_SILENCE = booleanPreferencesKey("flip_to_silence")
        val HIDE_CALLER_ID_NEXT = booleanPreferencesKey("hide_caller_id_next")
        val HIDE_CALLER_ID_PREFIX = stringPreferencesKey("hide_caller_id_prefix")
        val POST_CALL_SCREEN = booleanPreferencesKey("post_call_screen")
        val REDIAL_WHEN_FREE = booleanPreferencesKey("redial_when_free")
        val BIRTHDAY_NOTIFS = booleanPreferencesKey("birthday_notifs")
        val BLOCK_UNKNOWN = booleanPreferencesKey("block_unknown")
        val AI_SPAM_MODE = stringPreferencesKey("ai_spam_mode")
        val DND_FAV_ONLY = booleanPreferencesKey("dnd_fav_only")
        val DND_SCHEDULE_ENABLED = booleanPreferencesKey("dnd_schedule_enabled")
        val DND_START_MIN = intPreferencesKey("dnd_start_min")
        val DND_END_MIN = intPreferencesKey("dnd_end_min")
        val SCREENED_SUMMARY = booleanPreferencesKey("screened_summary")
        val DISPLAY_ORDER = stringPreferencesKey("display_order")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val AI_ONLINE_OPT_IN = booleanPreferencesKey("ai_online_opt_in")
        val LOOKUP_OPT_IN = booleanPreferencesKey("lookup_opt_in")
        val GOOGLE_SYNC_OPT_IN = booleanPreferencesKey("google_sync_opt_in")
        val TRANSCRIPTION_OPT_IN = booleanPreferencesKey("transcription_opt_in")
        val ENCRYPT_NOTES = booleanPreferencesKey("encrypt_notes")
        val BIOMETRIC_LOCK = booleanPreferencesKey("biometric_lock")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")

        val LAST_INCOMING_TS = longPreferencesKey("diag_last_incoming_ts")
        val LAST_SPAM_SCORE = intPreferencesKey("diag_last_spam_score")
        val LAST_SPAM_REASON = stringPreferencesKey("diag_last_spam_reason")
        val LAST_SPAM_SOURCE = stringPreferencesKey("diag_last_spam_source")
        val LAST_SPAM_TS = longPreferencesKey("diag_last_spam_ts")
    }

    private fun readSettings(prefs: Preferences): DialerSettings {
        fun <T : Enum<T>> enumOrDefault(key: Preferences.Key<String>, default: T, parser: (String) -> T): T {
            val raw = prefs[key] ?: return default
            return runCatching { parser(raw) }.getOrDefault(default)
        }
        return DialerSettings(
            themeMode = enumOrDefault(Keys.THEME_MODE, ThemeMode.SYSTEM) { ThemeMode.valueOf(it) },
            themeScheduleMode = enumOrDefault(Keys.THEME_SCHEDULE_MODE, ThemeScheduleMode.OFF) { ThemeScheduleMode.valueOf(it) },
            darkScheduleStartMinutes = prefs[Keys.DARK_START_MIN] ?: (18 * 60 + 30),
            darkScheduleEndMinutes = prefs[Keys.DARK_END_MIN] ?: (6 * 60 + 30),
            accentTheme = enumOrDefault(Keys.ACCENT_THEME, AccentTheme.BLUE) { AccentTheme.valueOf(it) },
            perTabAccents = prefs[Keys.PER_TAB_ACCENTS] ?: false,
            favoritesAccent = enumOrDefault(Keys.FAVORITES_ACCENT, AccentTheme.AMBER) { AccentTheme.valueOf(it) },
            recentsAccent = enumOrDefault(Keys.RECENTS_ACCENT, AccentTheme.BLUE) { AccentTheme.valueOf(it) },
            contactsAccent = enumOrDefault(Keys.CONTACTS_ACCENT, AccentTheme.TEAL) { AccentTheme.valueOf(it) },
            keypadAccent = enumOrDefault(Keys.KEYPAD_ACCENT, AccentTheme.GREEN) { AccentTheme.valueOf(it) },
            glassIntensity = prefs[Keys.GLASS_INTENSITY] ?: 1.0f,
            iconStyle = enumOrDefault(Keys.ICON_STYLE, IconStyleOption.LIQUID) { IconStyleOption.valueOf(it) },
            iconPack = enumOrDefault(Keys.ICON_PACK, IconPackOption.OUTLINE) { IconPackOption.valueOf(it) },
            uiDensity = enumOrDefault(Keys.UI_DENSITY, UiDensityOption.COMFORTABLE) { UiDensityOption.valueOf(it) },
            callScreenStyle = enumOrDefault(Keys.CALL_SCREEN_STYLE, CallScreenStyle.POSTER) { CallScreenStyle.valueOf(it) },
            dtmfTonesEnabled = prefs[Keys.DTMF_TONES] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            defaultSimSlot = prefs[Keys.DEFAULT_SIM] ?: 0,
            quickReply1 = prefs[Keys.QUICK_REPLY_1] ?: "Sorry, I can't talk right now.",
            quickReply2 = prefs[Keys.QUICK_REPLY_2] ?: "I'll call you right back.",
            quickReply3 = prefs[Keys.QUICK_REPLY_3] ?: "In a meeting — text me?",
            autoReplyOnDecline = prefs[Keys.AUTO_REPLY_DECLINE] ?: false,
            callRecordingConsent = prefs[Keys.CALL_RECORDING_CONSENT] ?: false,
            autoAnswerHeadset = prefs[Keys.AUTO_ANSWER_HEADSET] ?: false,
            vibrateOnConnect = prefs[Keys.VIBRATE_ON_CONNECT] ?: true,
            flashOnRing = prefs[Keys.FLASH_ON_RING] ?: false,
            pocketMode = prefs[Keys.POCKET_MODE] ?: true,
            increasingRingVolume = prefs[Keys.INCREASING_RING] ?: false,
            announceCallerName = prefs[Keys.ANNOUNCE_CALLER_NAME] ?: false,
            flipToSilence = prefs[Keys.FLIP_TO_SILENCE] ?: true,
            hideCallerIdNextCall = prefs[Keys.HIDE_CALLER_ID_NEXT] ?: false,
            hideCallerIdPrefix = prefs[Keys.HIDE_CALLER_ID_PREFIX] ?: "*31#",
            showPostCallScreen = prefs[Keys.POST_CALL_SCREEN] ?: true,
            redialWhenFreeEnabled = prefs[Keys.REDIAL_WHEN_FREE] ?: false,
            birthdayNotificationsEnabled = prefs[Keys.BIRTHDAY_NOTIFS] ?: true,
            blockUnknownCallers = prefs[Keys.BLOCK_UNKNOWN] ?: false,
            aiSpamMode = enumOrDefault(Keys.AI_SPAM_MODE, AiSpamMode.ON_DEVICE) { AiSpamMode.valueOf(it) },
            dndFavoritesOnly = prefs[Keys.DND_FAV_ONLY] ?: false,
            dndScheduleEnabled = prefs[Keys.DND_SCHEDULE_ENABLED] ?: false,
            dndStartMinutes = prefs[Keys.DND_START_MIN] ?: (22 * 60),
            dndEndMinutes = prefs[Keys.DND_END_MIN] ?: (7 * 60),
            screenedNotificationSummary = prefs[Keys.SCREENED_SUMMARY] ?: true,
            displayOrder = enumOrDefault(Keys.DISPLAY_ORDER, ContactNameOrder.FIRST_LAST) { ContactNameOrder.valueOf(it) },
            sortOrder = enumOrDefault(Keys.SORT_ORDER, ContactNameOrder.FIRST_LAST) { ContactNameOrder.valueOf(it) },
            aiOnlineOptIn = prefs[Keys.AI_ONLINE_OPT_IN] ?: false,
            reverseLookupOptIn = prefs[Keys.LOOKUP_OPT_IN] ?: false,
            googleSyncOptIn = prefs[Keys.GOOGLE_SYNC_OPT_IN] ?: false,
            onCallTranscriptionOptIn = prefs[Keys.TRANSCRIPTION_OPT_IN] ?: false,
            encryptSensitiveNotes = prefs[Keys.ENCRYPT_NOTES] ?: false,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK] ?: false,
            appLanguageTag = prefs[Keys.APP_LANGUAGE] ?: "",
            hasCompletedOnboarding = prefs[Keys.ONBOARDING_DONE] ?: false,
        )
    }

    val settings: Flow<DialerSettings> = context.dataStore.data.map { readSettings(it) }

    val diagnosticsStatus: Flow<DiagnosticsStatus> = context.dataStore.data.map { prefs ->
        DiagnosticsStatus(
            lastIncomingCallTimestamp = prefs[Keys.LAST_INCOMING_TS] ?: 0L,
            lastSpamScore = prefs[Keys.LAST_SPAM_SCORE] ?: -1,
            lastSpamReason = prefs[Keys.LAST_SPAM_REASON].orEmpty(),
            lastSpamSource = prefs[Keys.LAST_SPAM_SOURCE].orEmpty(),
            lastSpamTimestamp = prefs[Keys.LAST_SPAM_TS] ?: 0L,
        )
    }

    suspend fun recordIncomingCallTimestamp(ts: Long = System.currentTimeMillis()) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_INCOMING_TS] = ts
        }
    }

    suspend fun recordLastSpamResult(score: Int, reason: String, source: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SPAM_SCORE] = score
            prefs[Keys.LAST_SPAM_REASON] = reason
            prefs[Keys.LAST_SPAM_SOURCE] = source
            prefs[Keys.LAST_SPAM_TS] = System.currentTimeMillis()
        }
    }

    suspend fun updateSettings(transform: (DialerSettings) -> DialerSettings) {
        context.dataStore.edit { prefs ->
            val current = readSettings(prefs)
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.THEME_SCHEDULE_MODE] = next.themeScheduleMode.name
            prefs[Keys.DARK_START_MIN] = next.darkScheduleStartMinutes
            prefs[Keys.DARK_END_MIN] = next.darkScheduleEndMinutes
            prefs[Keys.ACCENT_THEME] = next.accentTheme.name
            prefs[Keys.PER_TAB_ACCENTS] = next.perTabAccents
            prefs[Keys.FAVORITES_ACCENT] = next.favoritesAccent.name
            prefs[Keys.RECENTS_ACCENT] = next.recentsAccent.name
            prefs[Keys.CONTACTS_ACCENT] = next.contactsAccent.name
            prefs[Keys.KEYPAD_ACCENT] = next.keypadAccent.name
            prefs[Keys.GLASS_INTENSITY] = next.glassIntensity
            prefs[Keys.ICON_STYLE] = next.iconStyle.name
            prefs[Keys.ICON_PACK] = next.iconPack.name
            prefs[Keys.UI_DENSITY] = next.uiDensity.name
            prefs[Keys.CALL_SCREEN_STYLE] = next.callScreenStyle.name
            prefs[Keys.DTMF_TONES] = next.dtmfTonesEnabled
            prefs[Keys.HAPTICS] = next.hapticsEnabled
            prefs[Keys.DEFAULT_SIM] = next.defaultSimSlot
            prefs[Keys.QUICK_REPLY_1] = next.quickReply1
            prefs[Keys.QUICK_REPLY_2] = next.quickReply2
            prefs[Keys.QUICK_REPLY_3] = next.quickReply3
            prefs[Keys.AUTO_REPLY_DECLINE] = next.autoReplyOnDecline
            prefs[Keys.CALL_RECORDING_CONSENT] = next.callRecordingConsent
            prefs[Keys.AUTO_ANSWER_HEADSET] = next.autoAnswerHeadset
            prefs[Keys.VIBRATE_ON_CONNECT] = next.vibrateOnConnect
            prefs[Keys.FLASH_ON_RING] = next.flashOnRing
            prefs[Keys.POCKET_MODE] = next.pocketMode
            prefs[Keys.INCREASING_RING] = next.increasingRingVolume
            prefs[Keys.ANNOUNCE_CALLER_NAME] = next.announceCallerName
            prefs[Keys.FLIP_TO_SILENCE] = next.flipToSilence
            prefs[Keys.HIDE_CALLER_ID_NEXT] = next.hideCallerIdNextCall
            prefs[Keys.HIDE_CALLER_ID_PREFIX] = next.hideCallerIdPrefix
            prefs[Keys.POST_CALL_SCREEN] = next.showPostCallScreen
            prefs[Keys.REDIAL_WHEN_FREE] = next.redialWhenFreeEnabled
            prefs[Keys.BIRTHDAY_NOTIFS] = next.birthdayNotificationsEnabled
            prefs[Keys.BLOCK_UNKNOWN] = next.blockUnknownCallers
            prefs[Keys.AI_SPAM_MODE] = next.aiSpamMode.name
            prefs[Keys.DND_FAV_ONLY] = next.dndFavoritesOnly
            prefs[Keys.DND_SCHEDULE_ENABLED] = next.dndScheduleEnabled
            prefs[Keys.DND_START_MIN] = next.dndStartMinutes
            prefs[Keys.DND_END_MIN] = next.dndEndMinutes
            prefs[Keys.SCREENED_SUMMARY] = next.screenedNotificationSummary
            prefs[Keys.DISPLAY_ORDER] = next.displayOrder.name
            prefs[Keys.SORT_ORDER] = next.sortOrder.name
            prefs[Keys.AI_ONLINE_OPT_IN] = next.aiOnlineOptIn
            prefs[Keys.LOOKUP_OPT_IN] = next.reverseLookupOptIn
            prefs[Keys.GOOGLE_SYNC_OPT_IN] = next.googleSyncOptIn
            prefs[Keys.TRANSCRIPTION_OPT_IN] = next.onCallTranscriptionOptIn
            prefs[Keys.ENCRYPT_NOTES] = next.encryptSensitiveNotes
            prefs[Keys.BIOMETRIC_LOCK] = next.biometricLockEnabled
            prefs[Keys.APP_LANGUAGE] = next.appLanguageTag
            prefs[Keys.ONBOARDING_DONE] = next.hasCompletedOnboarding
        }
    }

    suspend fun clearAllPreferences() {
        context.dataStore.edit { it.clear() }
    }
}
