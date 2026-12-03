package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AiSpamMode
import com.example.data.local.CallScreenStyle
import com.example.data.local.ContactNameOrder
import com.example.data.local.DialerSettings
import com.example.data.local.DiagnosticsStatus
import com.example.data.local.ICallDatabase
import com.example.data.local.IconStyleOption
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.model.BlockedRuleEntity
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.FavoriteChannel
import com.example.data.model.NumberTagEntity
import com.example.data.model.SpamCategory
import com.example.data.model.SpamLogEntity
import com.example.data.repository.AiIntelligenceRepository
import com.example.data.repository.BirthdayCelebration
import com.example.data.repository.DuplicateContactPair
import com.example.data.repository.FrequentCallerSummary
import com.example.data.repository.PhoneRepository
import com.example.data.repository.SpamRiskResult
import com.example.ui.components.ICallTab
import com.example.ui.theme.AccentTheme
import com.example.util.BackupPreviewSummary
import com.example.util.CollapsedCallGroup
import com.example.util.CryptoHelper
import com.example.util.ExportImportHelper
import com.example.util.NotificationHelper
import com.example.util.PhoneNumberHelper
import com.example.util.ShortcutAndWidgetHelper
import com.example.util.VisualVoicemailHelper
import com.example.util.VoicemailItem
import com.example.worker.AutoRedialWorker
import com.example.worker.ReminderDelayPreset
import com.example.worker.ReminderWorker
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class RecentsFilter(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    SPAM("Spam"),
    BLOCKED("Blocked"),
    UNKNOWN("Unknown"),
    SIM_1("SIM 1"),
    SIM_2("SIM 2"),
}

sealed interface ListUiState<out T> {
    data object Loading : ListUiState<Nothing>
    data class Success<T>(val data: T) : ListUiState<T>
    data class Error(val message: String) : ListUiState<Nothing>
}

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Success(val text: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

data class CallStatsSummary(
    val totalCalls: Int,
    val totalSeconds: Int,
    val outgoingCount: Int,
    val incomingCount: Int,
    val missedCount: Int,
    val blockedOrScreenedCount: Int,
)

class PhoneViewModel(application: Application) : AndroidViewModel(application) {
    private val database = ICallDatabase.getInstance(application)
    private val repository = PhoneRepository(database.iCallDao(), application)
    private val aiRepository = AiIntelligenceRepository(database.iCallDao(), application)
    private val preferences = UserPreferences(application)
    val voicemailHelper = VisualVoicemailHelper(application)

    val contacts: StateFlow<List<ContactEntity>> = repository.contacts
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val deletedContacts: StateFlow<List<ContactEntity>> = repository.deletedContacts
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val myCard: StateFlow<ContactEntity?> = repository.myCard
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val favorites: StateFlow<List<ContactEntity>> = repository.favorites
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callRecords: StateFlow<List<CallRecordEntity>> = repository.callRecords
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val blockedRules: StateFlow<List<BlockedRuleEntity>> = repository.blockedRules
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val spamLogs: StateFlow<List<SpamLogEntity>> = repository.spamLogs
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val numberTags: StateFlow<List<NumberTagEntity>> = repository.numberTags
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<DialerSettings> = preferences.settings
        .catch { emit(DialerSettings()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DialerSettings())

    val diagnosticsStatus: StateFlow<DiagnosticsStatus> = preferences.diagnosticsStatus
        .catch { emit(DiagnosticsStatus()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiagnosticsStatus())

    val frequentlyCalled: StateFlow<List<FrequentCallerSummary>> = combine(
        contacts,
        callRecords,
    ) { allContacts, records ->
        PhoneRepository.computeFrequentlyCalled(allContacts, records, days = 90L, limit = 6)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _todaysBirthdays = MutableStateFlow<List<BirthdayCelebration>>(emptyList())
    val todaysBirthdays: StateFlow<List<BirthdayCelebration>> = _todaysBirthdays.asStateFlow()

    private val _pendingBackupPreview = MutableStateFlow<BackupPreviewSummary?>(null)
    val pendingBackupPreview: StateFlow<BackupPreviewSummary?> = _pendingBackupPreview.asStateFlow()

    private val _selectedTab = MutableStateFlow(ICallTab.KEYPAD)
    val selectedTab: StateFlow<ICallTab> = _selectedTab.asStateFlow()

    private val _dialDigits = MutableStateFlow("")
    val dialDigits: StateFlow<String> = _dialDigits.asStateFlow()

    private val _selectedSimSlot = MutableStateFlow(0)
    val selectedSimSlot: StateFlow<Int> = _selectedSimSlot.asStateFlow()

    private val _keypadRegion = MutableStateFlow(PhoneNumberHelper.detectRegionIso(application))
    val keypadRegion: StateFlow<String> = _keypadRegion.asStateFlow()

    private val _recentsFilter = MutableStateFlow(RecentsFilter.ALL)
    val recentsFilter: StateFlow<RecentsFilter> = _recentsFilter.asStateFlow()

    private val _recentsSearchQuery = MutableStateFlow("")
    val recentsSearchQuery: StateFlow<String> = _recentsSearchQuery.asStateFlow()

    private val _recentsEditMode = MutableStateFlow(false)
    val recentsEditMode: StateFlow<Boolean> = _recentsEditMode.asStateFlow()

    private val _selectedRecentIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedRecentIds: StateFlow<Set<Long>> = _selectedRecentIds.asStateFlow()

    private val _contactSearchQuery = MutableStateFlow("")
    val contactSearchQuery: StateFlow<String> = _contactSearchQuery.asStateFlow()

    private val _contactGroupFilter = MutableStateFlow("All")
    val contactGroupFilter: StateFlow<String> = _contactGroupFilter.asStateFlow()

    private val _detailContact = MutableStateFlow<ContactEntity?>(null)
    val detailContact: StateFlow<ContactEntity?> = _detailContact.asStateFlow()

    private val _editingContact = MutableStateFlow<ContactEntity?>(null)
    val editingContact: StateFlow<ContactEntity?> = _editingContact.asStateFlow()

    private val _isContactEditorOpen = MutableStateFlow(false)
    val isContactEditorOpen: StateFlow<Boolean> = _isContactEditorOpen.asStateFlow()

    private val _prefilledEditorPhone = MutableStateFlow("")
    val prefilledEditorPhone: StateFlow<String> = _prefilledEditorPhone.asStateFlow()

    private val _isSettingsOpen = MutableStateFlow(false)
    val isSettingsOpen: StateFlow<Boolean> = _isSettingsOpen.asStateFlow()

    private val _isFavoritePickerOpen = MutableStateFlow(false)
    val isFavoritePickerOpen: StateFlow<Boolean> = _isFavoritePickerOpen.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _contactsError = MutableStateFlow<String?>(null)
    val contactsError: StateFlow<String?> = _contactsError.asStateFlow()

    private val _recentsError = MutableStateFlow<String?>(null)
    val recentsError: StateFlow<String?> = _recentsError.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _ussdResultMessage = MutableStateFlow<String?>(null)
    val ussdResultMessage: StateFlow<String?> = _ussdResultMessage.asStateFlow()

    private val _duplicatePairs = MutableStateFlow<List<DuplicateContactPair>>(emptyList())
    val duplicatePairs: StateFlow<List<DuplicateContactPair>> = _duplicatePairs.asStateFlow()

    private val _voicemails = MutableStateFlow<ListUiState<List<VoicemailItem>>>(ListUiState.Loading)
    val voicemails: StateFlow<ListUiState<List<VoicemailItem>>> = _voicemails.asStateFlow()

    private val _dialedSpamInsight = MutableStateFlow<SpamRiskResult?>(null)
    val dialedSpamInsight: StateFlow<SpamRiskResult?> = _dialedSpamInsight.asStateFlow()

    private val _aiAssistantState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    val aiAssistantState: StateFlow<AiTaskState> = _aiAssistantState.asStateFlow()

    private val _biometricUnlocked = MutableStateFlow(false)
    val biometricUnlocked: StateFlow<Boolean> = _biometricUnlocked.asStateFlow()

    init {
        viewModelScope.launch {
            repository.purgeExpiredDeletedContacts(30L)
            preferences.settings.first().let { s ->
                _selectedSimSlot.value = s.defaultSimSlot.coerceAtLeast(0)
            }
            refreshBirthdays()
        }
        viewModelScope.launch {
            repository.observeSystemContactsChanges().collect {
                repository.importDeviceContacts()
                refreshBirthdays()
            }
        }
    }

    val keypadMatchedContacts: StateFlow<List<ContactEntity>> = combine(
        _dialDigits,
        contacts,
    ) { digits, list ->
        PhoneNumberHelper.findBestMatches(digits, list)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredContacts: StateFlow<List<ContactEntity>> = combine(
        _contactSearchQuery,
        _contactGroupFilter,
        contacts,
        settings,
    ) { query, group, list, cfg ->
        val groupFiltered = if (group == "All") list else list.filter { it.groupLabel.equals(group, ignoreCase = true) }
        val searched = PhoneNumberHelper.smartSearchContacts(query, groupFiltered)
        if (cfg.sortOrder == ContactNameOrder.LAST_FIRST) {
            searched.sortedBy { "${it.lastName} ${it.firstName}".lowercase() }
        } else {
            searched.sortedBy { "${it.firstName} ${it.lastName}".lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val filteredCallRecords: StateFlow<List<CallRecordEntity>> = combine(
        _recentsFilter,
        _recentsSearchQuery,
        callRecords,
    ) { filter, query, records ->
        val byFilter = when (filter) {
            RecentsFilter.ALL -> records
            RecentsFilter.MISSED -> records.filter { it.direction == CallDirection.MISSED.name }
            RecentsFilter.SPAM -> records.filter {
                it.direction == CallDirection.SCREENED.name || it.spamScore >= 60
            }
            RecentsFilter.BLOCKED -> records.filter { it.direction == CallDirection.BLOCKED.name }
            RecentsFilter.UNKNOWN -> records.filter { it.contactId == null }
            RecentsFilter.SIM_1 -> records.filter { it.simSlot == 0 }
            RecentsFilter.SIM_2 -> records.filter { it.simSlot == 1 }
        }
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) byFilter else byFilter.filter {
            it.displayName.lowercase().contains(trimmed) ||
                it.phoneNumber.lowercase().contains(trimmed) ||
                it.locationLabel.lowercase().contains(trimmed) ||
                it.note.lowercase().contains(trimmed)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val collapsedCallGroups: StateFlow<List<CollapsedCallGroup>> = filteredCallRecords
        .combine(_recentsFilter) { records, _ ->
            PhoneNumberHelper.collapseConsecutiveCalls(records)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val callStats: StateFlow<CallStatsSummary> = callRecords
        .combine(_recentsFilter) { records, _ ->
            CallStatsSummary(
                totalCalls = records.size,
                totalSeconds = records.sumOf { it.durationSeconds },
                outgoingCount = records.count { it.direction == CallDirection.OUTGOING.name },
                incomingCount = records.count { it.direction == CallDirection.INCOMING.name },
                missedCount = records.count { it.direction == CallDirection.MISSED.name },
                blockedOrScreenedCount = records.count {
                    it.direction == CallDirection.BLOCKED.name || it.direction == CallDirection.SCREENED.name
                },
            )
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            CallStatsSummary(0, 0, 0, 0, 0, 0),
        )

    val missedCallsCount: StateFlow<Int> = callRecords
        .combine(_recentsFilter) { records, _ ->
            records.count { it.direction == CallDirection.MISSED.name }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    fun observeCallHistoryForContact(contact: ContactEntity): Flow<List<CallRecordEntity>> =
        repository.observeCallRecordsForContact(contact.id, contact.phoneNumber)

    fun selectTab(tab: ICallTab) {
        _selectedTab.value = tab
    }

    fun markBiometricUnlocked() {
        _biometricUnlocked.value = true
    }

    fun appendDigit(digit: String) {
        if (_dialDigits.value.length < 24) {
            _dialDigits.value += digit
            refreshDialedSpamHint(_dialDigits.value)
        }
    }

    fun replaceLastDigitWithPlus() {
        val current = _dialDigits.value
        _dialDigits.value = if (current.endsWith("0")) {
            current.dropLast(1) + "+"
        } else {
            "$current+"
        }
    }

    fun backspaceDigit() {
        val current = _dialDigits.value
        if (current.isNotEmpty()) {
            _dialDigits.value = current.dropLast(1)
            refreshDialedSpamHint(_dialDigits.value)
        }
    }

    fun clearDialDigits() {
        _dialDigits.value = ""
        _dialedSpamInsight.value = null
    }

    fun setDialDigits(number: String) {
        _dialDigits.value = PhoneNumberHelper.digitsOnly(number).take(24)
        refreshDialedSpamHint(_dialDigits.value)
    }

    fun cycleSelectedSim() {
        _selectedSimSlot.value = (_selectedSimSlot.value + 1) % 2
    }

    fun setKeypadRegion(iso: String) {
        _keypadRegion.value = iso
    }

    private fun refreshDialedSpamHint(number: String) {
        if (number.filter { it.isDigit() }.length < 7) {
            _dialedSpamInsight.value = null
            return
        }
        viewModelScope.launch {
            val res = aiRepository.assessCallerRisk(number, settings.value)
            _dialedSpamInsight.value = res
        }
    }

    suspend fun getSpeedDialContact(digit: Int): ContactEntity? = repository.getContactBySpeedDial(digit)

    fun handleUssdCode(code: String) {
        PhoneNumberHelper.sendUssdOrFallback(getApplication(), code) { msg ->
            _ussdResultMessage.value = msg
        }
    }

    fun consumeUssdResult() {
        _ussdResultMessage.value = null
    }

    fun setRecentsFilter(filter: RecentsFilter) {
        _recentsFilter.value = filter
    }

    fun setRecentsSearchQuery(query: String) {
        _recentsSearchQuery.value = query
    }

    fun toggleRecentsEditMode() {
        _recentsEditMode.value = !_recentsEditMode.value
        if (!_recentsEditMode.value) _selectedRecentIds.value = emptySet()
    }

    fun toggleSelectRecentIds(ids: List<Long>) {
        val cur = _selectedRecentIds.value.toMutableSet()
        if (ids.all { cur.contains(it) }) {
            cur.removeAll(ids.toSet())
        } else {
            cur.addAll(ids)
        }
        _selectedRecentIds.value = cur
    }

    fun deleteSelectedRecents() {
        val ids = _selectedRecentIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteCallRecordsByIds(ids)
            _selectedRecentIds.value = emptySet()
            _recentsEditMode.value = false
            _toastMessage.value = "Removed ${ids.size} call entries"
        }
    }

    fun setContactSearchQuery(query: String) {
        _contactSearchQuery.value = query
    }

    fun setContactGroupFilter(group: String) {
        _contactGroupFilter.value = group
    }

    fun openContactDetail(contact: ContactEntity) {
        _detailContact.value = contact
    }

    fun openContactDetailById(contactId: Long) {
        viewModelScope.launch {
            repository.getContactById(contactId)?.let { _detailContact.value = it }
        }
    }

    fun closeContactDetail() {
        _detailContact.value = null
    }

    fun openNewContactEditor(prefilledPhone: String = "") {
        _editingContact.value = null
        _prefilledEditorPhone.value = prefilledPhone
        _isContactEditorOpen.value = true
    }

    fun openEditContactEditor(contact: ContactEntity) {
        _editingContact.value = contact
        _prefilledEditorPhone.value = contact.phoneNumber
        _isContactEditorOpen.value = true
    }

    fun closeContactEditor() {
        _isContactEditorOpen.value = false
        _editingContact.value = null
        _prefilledEditorPhone.value = ""
    }

    fun saveContactFull(draft: ContactEntity) {
        if (draft.phoneNumber.isBlank() && draft.firstName.isBlank()) return
        viewModelScope.launch {
            val savedId = repository.saveContact(draft, encryptNotes = settings.value.encryptSensitiveNotes)
            if (_detailContact.value?.id == draft.id && draft.id != 0L) {
                _detailContact.value = repository.getContactById(savedId)
            }
            closeContactEditor()
            refreshBirthdays()
            _toastMessage.value = if (draft.id == 0L) "Contact saved" else "Contact updated"
        }
    }

    fun toggleFavorite(contact: ContactEntity, channel: FavoriteChannel = FavoriteChannel.CALL) {
        viewModelScope.launch {
            repository.toggleFavorite(contact, channel)
            if (_detailContact.value?.id == contact.id) {
                _detailContact.value = repository.getContactById(contact.id)
            }
        }
    }

    fun addFavorite(contact: ContactEntity, channel: FavoriteChannel = FavoriteChannel.CALL) {
        viewModelScope.launch {
            repository.setFavorite(contact.id, isFavorite = true, channel = channel)
            _isFavoritePickerOpen.value = false
            _toastMessage.value = "Added ${contact.fullName} to Favorites"
        }
    }

    fun updateFavoritesOrder(reordered: List<ContactEntity>) {
        viewModelScope.launch {
            repository.updateFavoritesOrder(reordered)
        }
    }

    fun toggleContactBlocked(contact: ContactEntity) {
        viewModelScope.launch {
            val nextBlocked = !contact.isBlocked
            repository.setContactBlocked(contact.id, nextBlocked, spam = nextBlocked, number = contact.phoneNumber)
            if (_detailContact.value?.id == contact.id) {
                _detailContact.value = repository.getContactById(contact.id)
            }
            _toastMessage.value = if (nextBlocked) "Blocked ${contact.fullName}" else "Unblocked ${contact.fullName}"
        }
    }

    fun deleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.softDeleteContact(contact.id)
            if (_detailContact.value?.id == contact.id) {
                _detailContact.value = null
            }
            refreshBirthdays()
            _toastMessage.value = "Moved ${contact.fullName} to Recently Deleted"
        }
    }

    fun restoreDeletedContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.restoreContact(contact.id)
            refreshBirthdays()
            _toastMessage.value = "Restored ${contact.fullName}"
        }
    }

    fun permanentlyDeleteContact(contact: ContactEntity) {
        viewModelScope.launch {
            repository.hardDeleteContact(contact.id)
        }
    }

    fun scanDuplicates() {
        viewModelScope.launch {
            val pairs = repository.findDuplicateGroups()
            _duplicatePairs.value = pairs
            if (pairs.isEmpty()) _toastMessage.value = "No duplicate numbers found"
        }
    }

    fun mergeDuplicate(pair: DuplicateContactPair) {
        viewModelScope.launch {
            repository.mergeContacts(pair.primary, pair.duplicate)
            _duplicatePairs.value = repository.findDuplicateGroups()
            _toastMessage.value = "Merged ${pair.primary.fullName}"
        }
    }

    fun deleteCallRecords(ids: List<Long>) {
        viewModelScope.launch {
            repository.deleteCallRecordsByIds(ids)
        }
    }

    fun clearAllCallRecords() {
        viewModelScope.launch {
            repository.clearAllCallRecords()
            _toastMessage.value = "Recent calls cleared"
        }
    }

    fun saveCallNote(recordId: Long, note: String) {
        viewModelScope.launch {
            repository.updateCallNote(recordId, note, encrypt = settings.value.encryptSensitiveNotes)
            _toastMessage.value = "Call note saved"
        }
    }

    fun saveNumberTag(rawNumber: String, tagLabel: String, note: String) {
        viewModelScope.launch {
            repository.saveNumberTag(rawNumber, tagLabel, note)
            _toastMessage.value = if (tagLabel.isBlank() && note.isBlank()) {
                "Cleared tag for $rawNumber"
            } else {
                "Saved tag '$tagLabel'"
            }
        }
    }

    fun deleteNumberTag(rawNumber: String) {
        viewModelScope.launch {
            repository.deleteNumberTag(rawNumber)
            _toastMessage.value = "Removed number tag"
        }
    }

    fun scheduleCallReminder(callerName: String, phoneNumber: String, preset: ReminderDelayPreset) {
        ReminderWorker.schedulePreset(getApplication(), callerName, phoneNumber, preset)
        _toastMessage.value = "Reminder set for ${preset.label}"
    }

    fun startAutoRedial(callerName: String, phoneNumber: String) {
        AutoRedialWorker.schedule(getApplication(), callerName, phoneNumber)
        _toastMessage.value = "Smart redial armed (up to 3 attempts)"
    }

    fun generateCallScript(callerName: String, topic: String) {
        viewModelScope.launch {
            _aiAssistantState.value = AiTaskState.Loading
            val res = aiRepository.generateCallScript(callerName, topic, settings.value)
            _aiAssistantState.value = res.fold(
                onSuccess = { AiTaskState.Success(it) },
                onFailure = { AiTaskState.Error(it.message ?: "Script generation failed") },
            )
        }
    }

    fun summarizeCallNoteWithAi(record: CallRecordEntity, notesOrTranscript: String) {
        viewModelScope.launch {
            _aiAssistantState.value = AiTaskState.Loading
            val res = aiRepository.summarizeCallNotes(
                callerName = record.displayName,
                durationSeconds = record.durationSeconds,
                notesOrTranscript = notesOrTranscript,
                settings = settings.value,
            )
            res.onSuccess { summary ->
                repository.updateCallAiSummary(record.id, summary)
                _aiAssistantState.value = AiTaskState.Success(summary)
            }.onFailure { err ->
                _aiAssistantState.value = AiTaskState.Error(err.message ?: "Summary failed")
            }
        }
    }

    fun resetAiAssistantState() {
        _aiAssistantState.value = AiTaskState.Idle
    }

    fun addBlockRule(pattern: String, label: String, reason: String) {
        viewModelScope.launch {
            repository.addBlockedRule(pattern, label, reason)
            _toastMessage.value = "Added block rule $pattern"
        }
    }

    fun deleteBlockRule(id: Long) {
        viewModelScope.launch {
            repository.deleteBlockedRule(id)
        }
    }

    fun importSystemBlockedNumbers() {
        viewModelScope.launch {
            repository.importSystemBlockedNumbers()
                .onSuccess { count ->
                    _toastMessage.value = if (count > 0) {
                        "Imported $count blocked number(s) from Android"
                    } else {
                        "System block list already synced"
                    }
                }
                .onFailure { err ->
                    _toastMessage.value = err.message ?: "Unable to import system block list"
                }
        }
    }

    fun exportBlockedRules(): Boolean {
        val content = ExportImportHelper.exportBlockedRulesJson(blockedRules.value)
        return ExportImportHelper.shareTextFile(
            context = getApplication(),
            fileName = "icall27_block_rules.json",
            mimeType = "application/json",
            content = content,
            chooserTitle = "Export Block Rules",
        )
    }

    fun reportSpamNumber(number: String, label: String, category: SpamCategory) {
        viewModelScope.launch {
            repository.reportSpam(number, label, category, blockToo = true)
            _toastMessage.value = "Reported $number as ${category.label}"
        }
    }

    fun clearSpamLogs() {
        viewModelScope.launch {
            repository.clearSpamLogs()
        }
    }

    fun refreshBirthdays() {
        viewModelScope.launch {
            _todaysBirthdays.value = runCatching { repository.getTodaysBirthdaysAndAnniversaries() }
                .getOrDefault(emptyList())
        }
    }

    fun checkBirthdaysNow() {
        viewModelScope.launch {
            val today = repository.getTodaysBirthdaysAndAnniversaries()
            _todaysBirthdays.value = today
            if (today.isEmpty()) {
                _toastMessage.value = "No birthdays or anniversaries today"
            } else {
                today.forEach { item ->
                    NotificationHelper.showBirthdayNotification(
                        context = getApplication(),
                        title = "${item.eventLabel}: ${item.displayName}",
                        body = "Today (${item.dateString}) — tap Call to wish them well.",
                        phoneNumber = item.phoneNumber,
                    )
                }
                _toastMessage.value = "Found ${today.size} celebration(s) today"
            }
        }
    }

    fun refreshDynamicShortcuts(context: Context = getApplication()) {
        val top = frequentlyCalled.value.firstOrNull()
        ShortcutAndWidgetHelper.updateDynamicShortcuts(
            context = context,
            mostCalledContactName = top?.displayName,
            mostCalledNumber = top?.phoneNumber,
            mostCalledContactId = top?.contact?.id,
        )
    }

    fun sendTestNotification(): Boolean {
        val sent = NotificationHelper.showTestNotification(getApplication())
        _toastMessage.value = if (sent) {
            "Test notification sent"
        } else {
            "Notifications permission is denied or blocked"
        }
        return sent
    }

    fun importDeviceContacts() {
        viewModelScope.launch {
            _isRefreshing.value = true
            _contactsError.value = null
            repository.importDeviceContacts()
                .onSuccess { count ->
                    refreshBirthdays()
                    _toastMessage.value = if (count > 0) {
                        "Imported $count device contact${if (count == 1) "" else "s"}"
                    } else {
                        "Device contacts are up to date"
                    }
                }
                .onFailure { err ->
                    _contactsError.value = err.message ?: "Unable to read contacts"
                }
            _isRefreshing.value = false
        }
    }

    fun syncSystemCallLog() {
        viewModelScope.launch {
            _isRefreshing.value = true
            _recentsError.value = null
            repository.syncSystemCallLog()
                .onSuccess { count ->
                    _toastMessage.value = if (count > 0) {
                        "Synced $count recent calls"
                    } else {
                        "Call log is up to date"
                    }
                }
                .onFailure { err ->
                    _recentsError.value = err.message ?: "Unable to read call log"
                }
            _isRefreshing.value = false
        }
    }

    fun loadVoicemails() {
        viewModelScope.launch {
            _voicemails.value = ListUiState.Loading
            voicemailHelper.loadSystemVoicemails()
                .onSuccess { list -> _voicemails.value = ListUiState.Success(list) }
                .onFailure { err ->
                    _voicemails.value = ListUiState.Error(
                        err.message ?: "Visual Voicemail requires carrier & default phone support on this device."
                    )
                }
        }
    }

    fun exportAllContactsVcf(): Boolean {
        val list = contacts.value
        val content = ExportImportHelper.contactsToVCardBatch(list)
        return ExportImportHelper.shareTextFile(
            context = getApplication(),
            fileName = "icall27_contacts.vcf",
            mimeType = "text/x-vcard",
            content = content,
            chooserTitle = "Share Contacts (.vcf)",
        )
    }

    fun exportSingleContactVcf(contact: ContactEntity): Boolean {
        val content = ExportImportHelper.contactToVCard(contact)
        return ExportImportHelper.shareTextFile(
            context = getApplication(),
            fileName = "${contact.firstName.ifBlank { "contact" }}.vcf",
            mimeType = "text/x-vcard",
            content = content,
            chooserTitle = "Share ${contact.fullName}",
        )
    }

    fun importVCardContent(rawVcf: String) {
        viewModelScope.launch {
            val parsed = ExportImportHelper.parseVCardContacts(rawVcf)
            val added = repository.insertImportedContacts(parsed)
            refreshBirthdays()
            _toastMessage.value = if (added > 0) "Imported $added contact(s) from vCard" else "No new contacts in vCard"
        }
    }

    fun exportRecents(asJson: Boolean): Boolean {
        val records = callRecords.value
        val content = if (asJson) {
            ExportImportHelper.callRecordsToJson(records)
        } else {
            ExportImportHelper.callRecordsToCsv(records)
        }
        return ExportImportHelper.shareTextFile(
            context = getApplication(),
            fileName = if (asJson) "icall27_calls.json" else "icall27_calls.csv",
            mimeType = if (asJson) "application/json" else "text/csv",
            content = content,
            chooserTitle = "Export Call History",
        )
    }

    fun buildEncryptedBackup(passphrase: String): Result<String> {
        return runCatching {
            val notesMap = contacts.value
                .filter { it.notes.isNotBlank() && it.phoneNumber.isNotBlank() }
                .associate { it.phoneNumber to CryptoHelper.decryptIfNeeded(it.notes) }

            val json = ExportImportHelper.buildBackupJson(
                settings = settings.value,
                favorites = favorites.value,
                blockedRules = blockedRules.value,
                numberTags = numberTags.value,
                contactNotes = notesMap,
            )
            ExportImportHelper.encryptBackupEnvelope(json, passphrase)
        }
    }

    fun shareEncryptedBackup(passphrase: String): Boolean {
        return buildEncryptedBackup(passphrase).fold(
            onSuccess = { payload ->
                ExportImportHelper.shareTextFile(
                    context = getApplication(),
                    fileName = "icall27_backup.enc.json",
                    mimeType = "application/json",
                    content = payload,
                    chooserTitle = "Share Encrypted iCall 27 Backup",
                )
            },
            onFailure = { err ->
                _toastMessage.value = err.message ?: "Passphrase required to encrypt backup"
                false
            },
        )
    }

    fun exportBackupJson(): Boolean {
        val notesMap = contacts.value
            .filter { it.notes.isNotBlank() && it.phoneNumber.isNotBlank() }
            .associate { it.phoneNumber to CryptoHelper.decryptIfNeeded(it.notes) }
        val json = ExportImportHelper.buildBackupJson(
            settings = settings.value,
            favorites = favorites.value,
            blockedRules = blockedRules.value,
            numberTags = numberTags.value,
            contactNotes = notesMap,
        )
        return ExportImportHelper.shareTextFile(
            context = getApplication(),
            fileName = "icall27_backup.json",
            mimeType = "application/json",
            content = json,
            chooserTitle = "Backup iCall 27 Settings & Rules",
        )
    }

    fun prepareBackupPreview(rawText: String, passphrase: String) {
        ExportImportHelper.decryptBackupEnvelope(rawText, passphrase)
            .onSuccess { (plainJson, wasEncrypted) ->
                val payload = ExportImportHelper.parseBackupJson(plainJson)
                if (payload == null) {
                    _toastMessage.value = "Invalid backup file structure"
                } else {
                    _pendingBackupPreview.value = ExportImportHelper.buildBackupPreview(payload, wasEncrypted)
                }
            }
            .onFailure { err ->
                _toastMessage.value = err.message ?: "Unable to unlock backup"
            }
    }

    fun dismissBackupPreview() {
        _pendingBackupPreview.value = null
    }

    fun applyPendingBackup() {
        val preview = _pendingBackupPreview.value ?: return
        applyBackupPayload(preview.payload)
        _pendingBackupPreview.value = null
    }

    fun restoreBackupJson(rawJson: String) {
        val payload = ExportImportHelper.parseBackupJson(rawJson)
        if (payload == null) {
            _toastMessage.value = "Invalid backup JSON file"
            return
        }
        applyBackupPayload(payload)
    }

    private fun applyBackupPayload(payload: com.example.util.BackupRestorePayload) {
        viewModelScope.launch {
            payload.blockedRules.forEach { rule ->
                repository.addBlockedRule(rule.pattern, rule.label, rule.reason)
            }
            payload.numberTags.forEach { tag ->
                repository.saveNumberTag(tag.rawNumber, tag.tagLabel, tag.note)
            }
            val all = repository.getContactsSnapshot()
            payload.favoriteNumbers.forEach { favNum ->
                val norm = PhoneNumberHelper.normalizeComparableDigits(favNum)
                all.firstOrNull { PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) == norm }?.let { match ->
                    repository.setFavorite(match.id, true, FavoriteChannel.CALL)
                }
            }
            val encrypt = settings.value.encryptSensitiveNotes
            payload.contactNotes.forEach { noteItem ->
                val norm = PhoneNumberHelper.normalizeComparableDigits(noteItem.phoneNumber)
                all.firstOrNull { PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) == norm }?.let { match ->
                    if (CryptoHelper.decryptIfNeeded(match.notes).isBlank()) {
                        repository.saveContact(match.copy(notes = noteItem.note), encryptNotes = encrypt)
                    }
                }
            }
            preferences.updateSettings { s ->
                s.copy(
                    quickReply1 = payload.quickReply1 ?: s.quickReply1,
                    quickReply2 = payload.quickReply2 ?: s.quickReply2,
                    quickReply3 = payload.quickReply3 ?: s.quickReply3,
                    dtmfTonesEnabled = payload.dtmfTonesEnabled ?: s.dtmfTonesEnabled,
                    hapticsEnabled = payload.hapticsEnabled ?: s.hapticsEnabled,
                    themeMode = payload.themeMode ?: s.themeMode,
                    themeScheduleMode = payload.themeScheduleMode ?: s.themeScheduleMode,
                    accentTheme = payload.accentTheme ?: s.accentTheme,
                    iconPack = payload.iconPack ?: s.iconPack,
                    uiDensity = payload.uiDensity ?: s.uiDensity,
                    announceCallerName = payload.announceCallerName ?: s.announceCallerName,
                    flipToSilence = payload.flipToSilence ?: s.flipToSilence,
                    hideCallerIdPrefix = payload.hideCallerIdPrefix ?: s.hideCallerIdPrefix,
                    redialWhenFreeEnabled = payload.redialWhenFreeEnabled ?: s.redialWhenFreeEnabled,
                    birthdayNotificationsEnabled = payload.birthdayNotificationsEnabled ?: s.birthdayNotificationsEnabled,
                    dndScheduleEnabled = payload.dndScheduleEnabled ?: s.dndScheduleEnabled,
                    dndStartMinutes = payload.dndStartMinutes ?: s.dndStartMinutes,
                    dndEndMinutes = payload.dndEndMinutes ?: s.dndEndMinutes,
                )
            }
            _toastMessage.value = "Backup restored"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllLocalData()
            preferences.clearAllPreferences()
            _todaysBirthdays.value = emptyList()
            _toastMessage.value = "All local data cleared"
        }
    }

    fun openSettings() {
        _isSettingsOpen.value = true
    }

    fun closeSettings() {
        _isSettingsOpen.value = false
    }

    fun openFavoritePicker() {
        _isFavoritePickerOpen.value = true
    }

    fun closeFavoritePicker() {
        _isFavoritePickerOpen.value = false
    }

    fun updateSettings(transform: (DialerSettings) -> DialerSettings) {
        viewModelScope.launch { preferences.updateSettings(transform) }
    }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }
    fun setAccentTheme(accent: AccentTheme) = updateSettings { it.copy(accentTheme = accent) }
    fun setGlassIntensity(intensity: Float) = updateSettings { it.copy(glassIntensity = intensity) }
    fun setIconStyle(style: IconStyleOption) = updateSettings { it.copy(iconStyle = style) }
    fun setCallScreenStyle(style: CallScreenStyle) = updateSettings { it.copy(callScreenStyle = style) }
    fun setDtmfTonesEnabled(enabled: Boolean) = updateSettings { it.copy(dtmfTonesEnabled = enabled) }
    fun setHapticsEnabled(enabled: Boolean) = updateSettings { it.copy(hapticsEnabled = enabled) }
    fun setAiSpamMode(mode: AiSpamMode) = updateSettings { it.copy(aiSpamMode = mode) }
    fun completeOnboarding() = updateSettings { it.copy(hasCompletedOnboarding = true) }

    fun consumeToast() {
        _toastMessage.value = null
    }
}
