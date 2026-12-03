package com.example

import android.content.Context
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ContactNameOrder
import com.example.data.local.DialerSettings
import com.example.data.local.DiagnosticsStatus
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.NumberTagEntity
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.HealthCheckScreen
import com.example.ui.screens.KeypadScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RestoreBackupPreviewSheet
import com.example.ui.theme.ICall27Theme
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.CallStatsSummary
import com.example.ui.viewmodel.ListUiState
import com.example.ui.viewmodel.RecentsFilter
import com.example.util.ExportImportHelper
import com.example.util.PhoneNumberHelper
import com.example.util.VisualVoicemailHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun readAppNameFromContext() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("iCall 27", context.getString(R.string.app_name))
    }

    @Test
    fun backupJsonRoundTrip_preservesFavoritesAndBlockedRules() {
        val settings = DialerSettings(quickReply1 = "Busy right now", dtmfTonesEnabled = false)
        val fav = ContactEntity(firstName = "Sam", lastName = "Lee", phoneNumber = "+14155550123")
        val rule = BlockedRuleEntity(pattern = "140*", label = "Telemarketers", isPattern = true)

        val json = ExportImportHelper.buildBackupJson(settings, listOf(fav), listOf(rule))
        val parsed = ExportImportHelper.parseBackupJson(json)
        assertNotNull(parsed)
        assertEquals(listOf("+14155550123"), parsed!!.favoriteNumbers)
        assertEquals(1, parsed.blockedRules.size)
        assertEquals("140*", parsed.blockedRules[0].pattern)
        assertEquals("Busy right now", parsed.quickReply1)
        assertEquals(false, parsed.dtmfTonesEnabled)
    }

    @Test
    fun keypadScreen_typingDigitsShowsFormattedNumberAndAddToContacts() {
        var digits by mutableStateOf("")
        composeRule.setContent {
            ICall27Theme(darkTheme = true) {
                KeypadScreen(
                    digits = digits,
                    regionIso = "US",
                    selectedSimSlot = 0,
                    matchedContacts = emptyList(),
                    spamInsight = null,
                    onRegionChange = {},
                    onCycleSim = {},
                    onDigitPress = { digits += it },
                    onZeroLongPress = {},
                    onOneLongPressVoicemail = {},
                    onSpeedDialLongPress = {},
                    onPasteNumber = {},
                    onBackspace = { if (digits.isNotEmpty()) digits = digits.dropLast(1) },
                    onClearAll = { digits = "" },
                    onCallClick = { _, _ -> },
                    onAddNumberClick = {},
                    onOpenSettings = {},
                    contentBottomPadding = PaddingValues(bottom = 80.dp),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("keypad_key_4").performClick()
        composeRule.onNodeWithTag("keypad_key_1").performClick()
        composeRule.onNodeWithTag("keypad_key_5").performClick()
        composeRule.waitForIdle()

        assertEquals("415", digits)
        composeRule.onNodeWithTag("keypad_add_number_button").assertIsDisplayed()
        composeRule.onNodeWithTag("keypad_backspace_button").assertIsDisplayed()
    }

    @Test
    fun contactsScreen_searchFiltersContactRows() {
        val clara = ContactEntity(id = 1L, firstName = "Clara", lastName = "Vance", phoneNumber = "+1 415 602 8814")
        val marcus = ContactEntity(id = 2L, firstName = "Marcus", lastName = "Holloway", phoneNumber = "+1 312 555 0194")
        var query by mutableStateOf("")
        composeRule.setContent {
            val shown = PhoneNumberHelper.smartSearchContacts(query, listOf(clara, marcus))
            ICall27Theme(darkTheme = false) {
                ContactsScreen(
                    contacts = shown,
                    deletedCount = 0,
                    myCard = null,
                    searchQuery = query,
                    selectedGroup = "All",
                    displayOrder = ContactNameOrder.FIRST_LAST,
                    isRefreshing = false,
                    errorMessage = null,
                    selectedDetailContact = null,
                    selectedDetailCalls = emptyList(),
                    onSearchQueryChange = { query = it },
                    onGroupChange = {},
                    onContactClick = {},
                    onCallContact = {},
                    onAddContactClick = {},
                    onSyncContactsClick = {},
                    onGrantContactsPermission = {},
                    onOpenDuplicates = {},
                    onOpenTrash = {},
                    onOpenSettings = {},
                    onToggleFavoriteDetail = {},
                    onToggleBlockedDetail = {},
                    onEditDetail = {},
                    onDeleteDetail = {},
                    onShareDetailVcf = {},
                    contentBottomPadding = PaddingValues(bottom = 80.dp),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clara Vance").assertExists()
        composeRule.onNodeWithText("Marcus Holloway").assertExists()

        composeRule.onNodeWithTag("contacts_search_input").performTextInput("Clara")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clara Vance").assertIsDisplayed()
        composeRule.onNodeWithText("Marcus Holloway").assertDoesNotExist()
    }

    @Test
    fun recentsScreen_displaysGroupedCallEntries() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        val records = listOf(
            CallRecordEntity(id = 1L, displayName = "Clara Vance", phoneNumber = "4156028814", direction = CallDirection.MISSED.name, timestamp = now),
            CallRecordEntity(id = 2L, displayName = "Clara Vance", phoneNumber = "4156028814", direction = CallDirection.MISSED.name, timestamp = now - 5_000),
        )
        val grouped = PhoneNumberHelper.collapseConsecutiveCalls(records)
        composeRule.setContent {
            ICall27Theme(darkTheme = true) {
                RecentsScreen(
                    groupedRecords = grouped,
                    filter = RecentsFilter.ALL,
                    searchQuery = "",
                    editMode = false,
                    selectedIds = emptySet(),
                    stats = CallStatsSummary(2, 0, 0, 0, 2, 0),
                    isRefreshing = false,
                    errorMessage = null,
                    voicemailState = ListUiState.Success(emptyList()),
                    voicemailHelper = VisualVoicemailHelper(context),
                    aiTaskState = AiTaskState.Idle,
                    onFilterChange = {},
                    onSearchQueryChange = {},
                    onToggleEditMode = {},
                    onToggleSelectIds = {},
                    onDeleteSelected = {},
                    onRefreshSync = {},
                    onGrantCallLogPermission = {},
                    onCallRecordClick = {},
                    onDeleteGroup = {},
                    onClearAllClick = {},
                    onOpenContactOrCreate = {},
                    onSaveCallNote = { _, _ -> },
                    onSummarizeNoteWithAi = { _, _ -> },
                    onResetAiState = {},
                    onBlockNumber = { _, _ -> },
                    onReportSpam = { _, _, _ -> },
                    onExportRecents = {},
                    onLoadVoicemails = {},
                    contentBottomPadding = PaddingValues(bottom = 80.dp),
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Clara Vance (2)").assertIsDisplayed()
    }

    @Test
    fun encryptedBackupRoundTrip_encryptsDecryptsAndBuildsPreview() {
        val settings = DialerSettings(announceCallerName = true, flipToSilence = false)
        val fav = ContactEntity(firstName = "Sam", lastName = "Lee", phoneNumber = "+14155550123", notes = "VIP note")
        val rule = BlockedRuleEntity(pattern = "140*", label = "Telemarketers", reason = "Spam burst", isPattern = true)
        val tag = NumberTagEntity(normalizedNumber = "8005550100", rawNumber = "8005550100", tagLabel = "Bank", note = "Fraud desk")

        val plainJson = ExportImportHelper.buildBackupJson(
            settings = settings,
            favorites = listOf(fav),
            blockedRules = listOf(rule),
            numberTags = listOf(tag),
            contactNotes = mapOf(fav.phoneNumber to "VIP note"),
        )
        val envelope = ExportImportHelper.encryptBackupEnvelope(plainJson, "secret-pass-27")
        assertTrue(ExportImportHelper.isEncryptedBackup(envelope))
        assertTrue(ExportImportHelper.decryptBackupEnvelope(envelope, "wrong-pass").isFailure)

        val (decrypted, wasEnc) = ExportImportHelper.decryptBackupEnvelope(envelope, "secret-pass-27").getOrThrow()
        assertTrue(wasEnc)
        val payload = ExportImportHelper.parseBackupJson(decrypted)
        assertNotNull(payload)
        val preview = ExportImportHelper.buildBackupPreview(payload!!, wasEnc)
        assertEquals(1, preview.favoriteCount)
        assertEquals(1, preview.blockedRuleCount)
        assertEquals(1, preview.numberTagCount)
        assertEquals(1, preview.contactNoteCount)
    }

    @Test
    fun healthCheckScreen_rendersChecksAndTriggersPreviewCallbacks() {
        var testNotifClicked = false
        var previewCallClicked = false
        composeRule.setContent {
            ICall27Theme(darkTheme = true) {
                HealthCheckScreen(
                    settings = DialerSettings(),
                    diagnosticsStatus = DiagnosticsStatus(),
                    isTelecomBound = false,
                    onBack = {},
                    onFixAction = {},
                    onSendTestNotification = { testNotifClicked = true },
                    onSimulateIncomingCallUi = { previewCallClicked = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("health_check_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("health_row_default_dialer").assertIsDisplayed()
        composeRule.onNodeWithTag("health_check_test_notif_button").performClick()
        composeRule.onNodeWithTag("health_check_preview_call_button").performClick()
        assertTrue(testNotifClicked)
        assertTrue(previewCallClicked)
    }

    @Test
    fun restoreBackupPreviewSheet_rendersCountsAndApplies() {
        val raw = ExportImportHelper.buildBackupJson(
            settings = DialerSettings(),
            favorites = listOf(ContactEntity(firstName = "Ava", lastName = "Chen", phoneNumber = "+14155550111")),
            blockedRules = listOf(BlockedRuleEntity(pattern = "140*", label = "Promo")),
            numberTags = listOf(NumberTagEntity(normalizedNumber = "8005550199", rawNumber = "8005550199", tagLabel = "Delivery")),
            contactNotes = emptyMap(),
        )
        val payload = ExportImportHelper.parseBackupJson(raw)!!
        val preview = ExportImportHelper.buildBackupPreview(payload, wasEncrypted = false)
        var applied = false
        composeRule.setContent {
            ICall27Theme(darkTheme = false) {
                RestoreBackupPreviewSheet(
                    preview = preview,
                    onApply = { applied = true },
                    onDismiss = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("restore_backup_preview_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Apply Restore").performClick()
        assertTrue(applied)
    }

    @Test
    fun keypadScreen_rendersPhase8QuickControls() {
        var hideToggled = false
        composeRule.setContent {
            ICall27Theme(darkTheme = true) {
                KeypadScreen(
                    digits = "",
                    regionIso = "US",
                    selectedSimSlot = 0,
                    matchedContacts = emptyList(),
                    spamInsight = null,
                    onRegionChange = {},
                    onCycleSim = {},
                    onDigitPress = {},
                    onZeroLongPress = {},
                    onOneLongPressVoicemail = {},
                    onSpeedDialLongPress = {},
                    onPasteNumber = {},
                    onBackspace = {},
                    onClearAll = {},
                    onCallClick = { _, _ -> },
                    onAddNumberClick = {},
                    onOpenSettings = {},
                    contentBottomPadding = PaddingValues(bottom = 80.dp),
                    onToggleHideCallerId = { hideToggled = true },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("keypad_medical_id_button").assertIsDisplayed()
        composeRule.onNodeWithTag("keypad_smart_search_button").assertIsDisplayed()
        composeRule.onNodeWithTag("keypad_hide_id_toggle").performClick()
        assertTrue(hideToggled)
    }
}
