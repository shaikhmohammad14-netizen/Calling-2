package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.resolveIsDarkTheme
import com.example.data.model.ContactEntity
import com.example.service.CallStateManager
import com.example.ui.components.ICallTab
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.LiquidFloatingNavBar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.screens.AddEditContactSheet
import com.example.ui.screens.BackupPassphrasePromptDialog
import com.example.ui.screens.ContactDetailOverlay
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DuplicatesSheet
import com.example.ui.screens.EncryptedBackupExportDialog
import com.example.ui.screens.FavoritePickerSheet
import com.example.ui.screens.FavoritesScreen
import com.example.ui.screens.HealthCheckScreen
import com.example.ui.screens.KeypadScreen
import com.example.ui.screens.OnboardingOverlay
import com.example.ui.screens.PostCallSummaryDialog
import com.example.ui.screens.QrShareContactSheet
import com.example.ui.screens.RecentlyDeletedSheet
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RestoreBackupPreviewSheet
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.UnifiedSmartSearchSheet
import com.example.ui.screens.UnknownNumberTagSheet
import com.example.ui.screens.UssdResultDialog
import com.example.ui.theme.ICall27Theme
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSRedDark
import com.example.ui.viewmodel.PhoneViewModel
import com.example.util.CallLauncher
import com.example.util.DiagnosticFixAction
import com.example.util.DialerFeedback
import com.example.util.ExportImportHelper
import com.example.util.NotificationHelper
import com.example.util.PhoneNumberHelper
import com.example.util.QrCodeHelper
import com.example.util.RoleAndSystemHelper
import com.example.util.ShortcutAndWidgetHelper
import com.example.util.SystemDiagnosticsHelper
import com.example.util.configureAppCheck
import com.example.worker.BirthdayCheckWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : FragmentActivity() {
    private val incomingIntentFlow = MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        PhoneNumberHelper.init(applicationContext)
        NotificationHelper.ensureChannels(applicationContext)
        incomingIntentFlow.value = intent

        setContent {
            val viewModel: PhoneViewModel = viewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
            val pendingIntent by incomingIntentFlow.collectAsStateWithLifecycle()
            val darkTheme = resolveIsDarkTheme(settings, isSystemInDarkTheme())
            val activeAccent = settings.resolveAccentForTab(selectedTab.ordinal)

            ICall27Theme(
                darkTheme = darkTheme,
                accentTheme = activeAccent,
                glassIntensity = settings.glassIntensity,
                iconPack = settings.iconPack,
                uiDensity = settings.uiDensity,
            ) {
                ICall27App(
                    activity = this,
                    viewModel = viewModel,
                    incomingIntent = pendingIntent,
                    onConsumeIntent = { incomingIntentFlow.value = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntentFlow.value = intent
    }
}

@Composable
fun ICall27App(
    activity: FragmentActivity,
    viewModel: PhoneViewModel,
    incomingIntent: Intent?,
    onConsumeIntent: () -> Unit,
) {
    val context = LocalContext.current
    val feedback = remember(context) { DialerFeedback(context) }
    DisposableEffect(feedback) {
        onDispose { feedback.release() }
    }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val dialDigits by viewModel.dialDigits.collectAsStateWithLifecycle()
    val keypadRegion by viewModel.keypadRegion.collectAsStateWithLifecycle()
    val selectedSimSlot by viewModel.selectedSimSlot.collectAsStateWithLifecycle()
    val matchedContacts by viewModel.keypadMatchedContacts.collectAsStateWithLifecycle()
    val dialedSpamInsight by viewModel.dialedSpamInsight.collectAsStateWithLifecycle()
    val contacts by viewModel.filteredContacts.collectAsStateWithLifecycle()
    val deletedContacts by viewModel.deletedContacts.collectAsStateWithLifecycle()
    val allContacts by viewModel.contacts.collectAsStateWithLifecycle()
    val myCard by viewModel.myCard.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val groupedRecents by viewModel.collapsedCallGroups.collectAsStateWithLifecycle()
    val recentsFilter by viewModel.recentsFilter.collectAsStateWithLifecycle()
    val recentsSearchQuery by viewModel.recentsSearchQuery.collectAsStateWithLifecycle()
    val recentsEditMode by viewModel.recentsEditMode.collectAsStateWithLifecycle()
    val selectedRecentIds by viewModel.selectedRecentIds.collectAsStateWithLifecycle()
    val callStats by viewModel.callStats.collectAsStateWithLifecycle()
    val missedCount by viewModel.missedCallsCount.collectAsStateWithLifecycle()
    val callRecords by viewModel.callRecords.collectAsStateWithLifecycle()
    val contactSearchQuery by viewModel.contactSearchQuery.collectAsStateWithLifecycle()
    val contactGroupFilter by viewModel.contactGroupFilter.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val blockedRules by viewModel.blockedRules.collectAsStateWithLifecycle()
    val spamLogs by viewModel.spamLogs.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val contactsError by viewModel.contactsError.collectAsStateWithLifecycle()
    val recentsError by viewModel.recentsError.collectAsStateWithLifecycle()
    val voicemails by viewModel.voicemails.collectAsStateWithLifecycle()
    val aiAssistantState by viewModel.aiAssistantState.collectAsStateWithLifecycle()
    val biometricUnlocked by viewModel.biometricUnlocked.collectAsStateWithLifecycle()
    val duplicatePairs by viewModel.duplicatePairs.collectAsStateWithLifecycle()
    val numberTags by viewModel.numberTags.collectAsStateWithLifecycle()
    val diagnosticsStatus by viewModel.diagnosticsStatus.collectAsStateWithLifecycle()
    val frequentlyCalled by viewModel.frequentlyCalled.collectAsStateWithLifecycle()
    val todaysBirthdays by viewModel.todaysBirthdays.collectAsStateWithLifecycle()
    val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
    val isTelecomBound by CallStateManager.isInCallServiceBound.collectAsStateWithLifecycle()

    val numberTagsMap = remember(numberTags) {
        numberTags.associateBy { it.normalizedNumber }
    }
    val todaysBirthdayIds = remember(todaysBirthdays) {
        todaysBirthdays.map { it.contactId }.toSet()
    }

    val detailContact by viewModel.detailContact.collectAsStateWithLifecycle()
    val isContactEditorOpen by viewModel.isContactEditorOpen.collectAsStateWithLifecycle()
    val editingContact by viewModel.editingContact.collectAsStateWithLifecycle()
    val prefilledPhone by viewModel.prefilledEditorPhone.collectAsStateWithLifecycle()
    val isSettingsOpen by viewModel.isSettingsOpen.collectAsStateWithLifecycle()
    val isFavoritePickerOpen by viewModel.isFavoritePickerOpen.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val ussdResultMessage by viewModel.ussdResultMessage.collectAsStateWithLifecycle()

    val activeCalls by CallStateManager.calls.collectAsStateWithLifecycle()
    val isCallMinimized by CallStateManager.isCallMinimized.collectAsStateWithLifecycle()
    val lastCompletedCall by CallStateManager.lastCompletedCall.collectAsStateWithLifecycle()

    var showDuplicatesSheet by remember { mutableStateOf(false) }
    var showTrashSheet by remember { mutableStateOf(false) }
    var showHealthCheck by remember { mutableStateOf(false) }
    var showSmartSearch by remember { mutableStateOf(false) }
    var qrShareContact by remember { mutableStateOf<ContactEntity?>(null) }
    var tagEditorNumber by remember { mutableStateOf<String?>(null) }
    var showEncryptedExportDialog by remember { mutableStateOf(false) }
    var pendingEncryptedRawForUnlock by remember { mutableStateOf<String?>(null) }
    var pendingEncryptedSavePayload by remember { mutableStateOf<String?>(null) }
    var showMedicalFallbackDialog by remember { mutableStateOf(false) }
    var localNotice by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage, localNotice) {
        val msg = toastMessage ?: localNotice
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToast()
            localNotice = null
        }
    }

    LaunchedEffect(Unit) {
        BirthdayCheckWorker.enqueuePeriodic(context.applicationContext)
    }

    LaunchedEffect(frequentlyCalled) {
        viewModel.refreshDynamicShortcuts(context.applicationContext)
    }

    // Handle external intents (tel:, DIAL, SEND, launcher shortcuts, widgets)
    LaunchedEffect(incomingIntent, callRecords, allContacts) {
        val intent = incomingIntent ?: return@LaunchedEffect
        when (intent.action) {
            Intent.ACTION_DIAL, Intent.ACTION_VIEW -> {
                val number = intent.data?.schemeSpecificPart.orEmpty()
                if (number.isNotBlank()) {
                    viewModel.setDialDigits(number)
                }
                viewModel.selectTab(ICallTab.KEYPAD)
                onConsumeIntent()
            }
            Intent.ACTION_SEND -> {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                val extracted = PhoneNumberHelper.digitsOnly(sharedText)
                if (extracted.isNotBlank()) {
                    viewModel.setDialDigits(extracted)
                    viewModel.selectTab(ICallTab.KEYPAD)
                }
                onConsumeIntent()
            }
            "com.example.ACTION_OPEN_KEYPAD" -> {
                viewModel.selectTab(ICallTab.KEYPAD)
                onConsumeIntent()
            }
            "com.example.ACTION_OPEN_FAVORITES" -> {
                viewModel.selectTab(ICallTab.FAVORITES)
                onConsumeIntent()
            }
            "com.example.ACTION_OPEN_RECENTS" -> {
                viewModel.selectTab(ICallTab.RECENTS)
                onConsumeIntent()
            }
            "com.example.ACTION_REDIAL_LAST" -> {
                val lastNumber = callRecords.firstOrNull()?.phoneNumber
                if (!lastNumber.isNullOrBlank()) {
                    CallLauncher.placeCallOrOpenDialer(context, lastNumber)
                    onConsumeIntent()
                } else {
                    viewModel.selectTab(ICallTab.RECENTS)
                }
            }
            ShortcutAndWidgetHelper.ACTION_CALL_CONTACT_DIRECT -> {
                val directNum = intent.getStringExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_NUMBER)
                    ?: intent.data?.schemeSpecificPart.orEmpty()
                val directName = intent.getStringExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_NAME)
                val directId = intent.getLongExtra(ShortcutAndWidgetHelper.EXTRA_DIRECT_CONTACT_ID, -1L)
                val matched = allContacts.firstOrNull { it.id == directId }
                if (directNum.isNotBlank()) {
                    CallLauncher.placeCallOrOpenDialer(
                        context = context,
                        phoneNumber = directNum,
                        callerName = matched?.fullName ?: directName ?: directNum,
                        contactId = matched?.id ?: directId.takeIf { it > 0L },
                        avatarIndex = matched?.avatarGradientIndex ?: 0,
                        label = matched?.label ?: "Mobile",
                        simSlot = matched?.preferredSimSlot?.takeIf { it >= 0 } ?: selectedSimSlot,
                        photoUri = matched?.photoUri,
                    )
                }
                onConsumeIntent()
            }
            else -> onConsumeIntent()
        }
    }

    var pendingCarrierNumber by remember { mutableStateOf<String?>(null) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.importDeviceContacts()
        else localNotice = context.getString(R.string.permission_contacts_desc)
    }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) viewModel.syncSystemCallLog()
        else localNotice = context.getString(R.string.permission_calllog_desc)
    }

    val singlePermFixLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        localNotice = if (granted) "Permission granted" else "Permission denied — you can enable it in Android Settings"
    }

    val callPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        pendingCarrierNumber?.let { num ->
            CallLauncher.launchSystemCarrierCall(context, num)
            pendingCarrierNumber = null
        }
    }

    val multiPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.READ_CONTACTS] == true) viewModel.importDeviceContacts()
        if (results[Manifest.permission.READ_CALL_LOG] == true) viewModel.syncSystemCallLog()
    }

    val roleRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { _ ->
        localNotice = if (RoleAndSystemHelper.isDefaultDialer(context)) {
            "iCall 27 is active as your default phone app"
        } else {
            "System role preference updated"
        }
    }

    val saveEncryptedFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val payload = pendingEncryptedSavePayload
        pendingEncryptedSavePayload = null
        if (uri != null && !payload.isNullOrBlank()) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(payload.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                localNotice = "Encrypted backup saved"
            }.onFailure {
                localNotice = "Unable to save encrypted backup file"
            }
        }
    }

    fun requestOnboardingPermissions() {
        val perms = buildList {
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.READ_CALL_LOG)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        multiPermissionsLauncher.launch(perms.toTypedArray())
    }

    fun startCall(number: String, contact: ContactEntity?, isVideo: Boolean = false) {
        if (number.isBlank()) return
        if (settings.hapticsEnabled) feedback.performHeavyClick()
        if (PhoneNumberHelper.isUssdOrMmiCode(number)) {
            viewModel.handleUssdCode(number)
            return
        }
        val shouldHideId = settings.hideCallerIdNextCall &&
            !PhoneNumberHelper.isEmergencyNumber(number, context)
        val dialTarget = if (shouldHideId) {
            val prefix = settings.hideCallerIdPrefix
            viewModel.updateSettings { it.copy(hideCallerIdNextCall = false) }
            if (number.startsWith(prefix)) number else "$prefix$number"
        } else {
            number
        }
        val simSlot = contact?.preferredSimSlot?.takeIf { it >= 0 } ?: selectedSimSlot
        CallLauncher.placeCallOrOpenDialer(
            context = context,
            phoneNumber = dialTarget,
            callerName = contact?.fullName ?: number,
            contactId = contact?.id,
            avatarIndex = contact?.avatarGradientIndex ?: (number.hashCode() and 0x7FFFFFFF),
            isVideo = isVideo,
            label = contact?.label ?: "Mobile",
            simSlot = simSlot,
            photoUri = contact?.photoUri,
        )
    }

    fun openMedicalOrEmergencyInfo() {
        if (!SystemDiagnosticsHelper.openEmergencyMedicalInfo(context)) {
            showMedicalFallbackDialog = true
        }
    }

    fun handleDiagnosticFixAction(action: DiagnosticFixAction) {
        when (action) {
            DiagnosticFixAction.NONE -> Unit
            DiagnosticFixAction.REQUEST_DEFAULT_DIALER -> {
                val intent = RoleAndSystemHelper.buildDefaultDialerRoleIntent(context)
                if (intent != null) runCatching { roleRequestLauncher.launch(intent) }
                else localNotice = "Default phone role unavailable or already held"
            }
            DiagnosticFixAction.REQUEST_CALL_SCREENING -> {
                val intent = RoleAndSystemHelper.buildCallScreeningRoleIntent(context)
                if (intent != null) runCatching { roleRequestLauncher.launch(intent) }
                else localNotice = "Call screening role unavailable or already held"
            }
            DiagnosticFixAction.REQUEST_PERMISSION_NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    singlePermFixLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    runCatching { context.startActivity(SystemDiagnosticsHelper.buildAppDetailsSettingsIntent(context)) }
                }
            }
            DiagnosticFixAction.REQUEST_PERMISSION_CONTACTS -> {
                contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            }
            DiagnosticFixAction.REQUEST_PERMISSION_CALL_LOG -> {
                callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
            }
            DiagnosticFixAction.REQUEST_PERMISSION_PHONE -> {
                multiPermissionsLauncher.launch(arrayOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE))
            }
            DiagnosticFixAction.REQUEST_PERMISSION_AUDIO -> {
                singlePermFixLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
            DiagnosticFixAction.OPEN_FULL_SCREEN_INTENT_SETTINGS -> {
                val fsiIntent = SystemDiagnosticsHelper.buildFullScreenIntentSettingsIntent(context)
                if (fsiIntent != null) {
                    runCatching { context.startActivity(fsiIntent) }
                        .onFailure {
                            runCatching { context.startActivity(SystemDiagnosticsHelper.buildAppDetailsSettingsIntent(context)) }
                        }
                } else {
                    runCatching { context.startActivity(SystemDiagnosticsHelper.buildAppDetailsSettingsIntent(context)) }
                }
            }
            DiagnosticFixAction.OPEN_BATTERY_OPTIMIZATION_SETTINGS -> {
                runCatching { context.startActivity(SystemDiagnosticsHelper.buildBatterySettingsIntent()) }
                    .onFailure {
                        runCatching { context.startActivity(SystemDiagnosticsHelper.buildAppDetailsSettingsIntent(context)) }
                    }
            }
        }
    }

    fun startCarrierCall(number: String) {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            CallLauncher.launchSystemCarrierCall(context, number)
        } else {
            pendingCarrierNumber = number
            callPermissionLauncher.launch(Manifest.permission.CALL_PHONE)
        }
    }

    val requiresLock = settings.biometricLockEnabled &&
        !biometricUnlocked &&
        (selectedTab == ICallTab.RECENTS || selectedTab == ICallTab.CONTACTS)

    LaunchedEffect(requiresLock, selectedTab) {
        if (requiresLock && RoleAndSystemHelper.canUseBiometrics(context)) {
            RoleAndSystemHelper.authenticateBiometric(
                activity = activity,
                title = "Unlock iCall 27",
                subtitle = "Verify identity to view private calls and contacts",
                onSuccess = { viewModel.markBiometricUnlocked() },
                onError = { msg -> localNotice = msg },
            )
        }
    }

    val detailCallHistory = detailContact?.let { c ->
        viewModel.observeCallHistoryForContact(c).collectAsStateWithLifecycle(initialValue = emptyList()).value
    }.orEmpty()

    LiquidBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 96.dp),
                )
            },
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                val navBottomPadding = PaddingValues(bottom = 92.dp)

                Crossfade(
                    targetState = selectedTab,
                    animationSpec = tween(durationMillis = 180),
                    label = "main_tab_crossfade",
                ) { tab ->
                    when (tab) {
                        ICallTab.FAVORITES -> FavoritesScreen(
                            favorites = favorites,
                            onCallFavorite = { contact ->
                                startCall(
                                    number = contact.phoneNumber,
                                    contact = contact,
                                    isVideo = contact.favoriteChannel == "VIDEO",
                                )
                            },
                            onFavoriteInfoClick = { viewModel.openContactDetail(it) },
                            onRemoveFavorite = { contact -> viewModel.toggleFavorite(contact) },
                            onReorderFavorites = viewModel::updateFavoritesOrder,
                            onAddFavoriteClick = { viewModel.openFavoritePicker() },
                            contentBottomPadding = navBottomPadding,
                            frequentlyCalled = frequentlyCalled,
                            onCallFrequent = { summary -> startCall(summary.phoneNumber, summary.contact) },
                        )

                        ICallTab.RECENTS -> {
                            if (requiresLock) {
                                BiometricLockOverlay(
                                    onUnlockClick = {
                                        RoleAndSystemHelper.authenticateBiometric(
                                            activity = activity,
                                            title = "Unlock Recents",
                                            subtitle = "Verify identity to view call history",
                                            onSuccess = { viewModel.markBiometricUnlocked() },
                                            onError = { msg -> localNotice = msg },
                                        )
                                    },
                                )
                            } else {
                                RecentsScreen(
                                    groupedRecords = groupedRecents,
                                    filter = recentsFilter,
                                    searchQuery = recentsSearchQuery,
                                    editMode = recentsEditMode,
                                    selectedIds = selectedRecentIds,
                                    stats = callStats,
                                    isRefreshing = isRefreshing,
                                    errorMessage = recentsError,
                                    voicemailState = voicemails,
                                    voicemailHelper = viewModel.voicemailHelper,
                                    aiTaskState = aiAssistantState,
                                    onFilterChange = viewModel::setRecentsFilter,
                                    onSearchQueryChange = viewModel::setRecentsSearchQuery,
                                    onToggleEditMode = viewModel::toggleRecentsEditMode,
                                    onToggleSelectIds = viewModel::toggleSelectRecentIds,
                                    onDeleteSelected = viewModel::deleteSelectedRecents,
                                    onRefreshSync = viewModel::syncSystemCallLog,
                                    onGrantCallLogPermission = {
                                        callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG)
                                    },
                                    onCallRecordClick = { record ->
                                        val linked = allContacts.firstOrNull { it.id == record.contactId }
                                        startCall(record.phoneNumber, linked)
                                    },
                                    onDeleteGroup = viewModel::deleteCallRecords,
                                    onClearAllClick = viewModel::clearAllCallRecords,
                                    onOpenContactOrCreate = { record ->
                                        val contactId = record.contactId
                                        if (contactId != null) viewModel.openContactDetailById(contactId)
                                        else viewModel.openNewContactEditor(record.phoneNumber)
                                    },
                                    onSaveCallNote = viewModel::saveCallNote,
                                    onSummarizeNoteWithAi = viewModel::summarizeCallNoteWithAi,
                                    onResetAiState = viewModel::resetAiAssistantState,
                                    onBlockNumber = { number, label ->
                                        viewModel.addBlockRule(number, label, "Blocked from Recents")
                                    },
                                    onReportSpam = viewModel::reportSpamNumber,
                                    onExportRecents = { asJson ->
                                        if (!viewModel.exportRecents(asJson)) {
                                            localNotice = "Unable to export call history"
                                        }
                                    },
                                    onLoadVoicemails = viewModel::loadVoicemails,
                                    contentBottomPadding = navBottomPadding,
                                    numberTagsMap = numberTagsMap,
                                    onScheduleReminder = viewModel::scheduleCallReminder,
                                    onEditNumberTag = { num -> tagEditorNumber = num },
                                    onOpenSmartSearch = { showSmartSearch = true },
                                )
                            }
                        }

                        ICallTab.CONTACTS -> {
                            if (requiresLock) {
                                BiometricLockOverlay(
                                    onUnlockClick = {
                                        RoleAndSystemHelper.authenticateBiometric(
                                            activity = activity,
                                            title = "Unlock Contacts",
                                            subtitle = "Verify identity to view contacts",
                                            onSuccess = { viewModel.markBiometricUnlocked() },
                                            onError = { msg -> localNotice = msg },
                                        )
                                    },
                                )
                            } else {
                                ContactsScreen(
                                    contacts = contacts,
                                    deletedCount = deletedContacts.size,
                                    myCard = myCard,
                                    searchQuery = contactSearchQuery,
                                    selectedGroup = contactGroupFilter,
                                    displayOrder = settings.displayOrder,
                                    isRefreshing = isRefreshing,
                                    errorMessage = contactsError,
                                    selectedDetailContact = detailContact,
                                    selectedDetailCalls = detailCallHistory,
                                    onSearchQueryChange = viewModel::setContactSearchQuery,
                                    onGroupChange = viewModel::setContactGroupFilter,
                                    onContactClick = viewModel::openContactDetail,
                                    onCallContact = { contact -> startCall(contact.phoneNumber, contact) },
                                    onAddContactClick = { viewModel.openNewContactEditor() },
                                    onSyncContactsClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.READ_CONTACTS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) viewModel.importDeviceContacts()
                                        else contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    onGrantContactsPermission = {
                                        contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                                    },
                                    onOpenDuplicates = {
                                        viewModel.scanDuplicates()
                                        showDuplicatesSheet = true
                                    },
                                    onOpenTrash = { showTrashSheet = true },
                                    onOpenSettings = viewModel::openSettings,
                                    onToggleFavoriteDetail = { viewModel.toggleFavorite(it) },
                                    onToggleBlockedDetail = viewModel::toggleContactBlocked,
                                    onEditDetail = viewModel::openEditContactEditor,
                                    onDeleteDetail = viewModel::deleteContact,
                                    onShareDetailVcf = { viewModel.exportSingleContactVcf(it) },
                                    contentBottomPadding = navBottomPadding,
                                    todaysBirthdayIds = todaysBirthdayIds,
                                    onScanQrClick = {
                                        QrCodeHelper.scanQrCode(
                                            context = context,
                                            onResult = { raw ->
                                                val parsed = QrCodeHelper.parseScannedQrPayload(raw)
                                                when {
                                                    parsed.size == 1 -> viewModel.saveContactFull(parsed.first())
                                                    parsed.size > 1 -> viewModel.importVCardContent(raw)
                                                    else -> localNotice = "QR code did not contain a valid contact or phone number"
                                                }
                                            },
                                            onCancelled = {},
                                            onError = { err -> localNotice = err },
                                        )
                                    },
                                    onOpenSmartSearch = { showSmartSearch = true },
                                )
                            }
                        }

                        ICallTab.KEYPAD -> KeypadScreen(
                            digits = dialDigits,
                            regionIso = keypadRegion,
                            selectedSimSlot = selectedSimSlot,
                            matchedContacts = matchedContacts,
                            spamInsight = dialedSpamInsight,
                            onRegionChange = viewModel::setKeypadRegion,
                            onCycleSim = viewModel::cycleSelectedSim,
                            onDigitPress = { digit ->
                                viewModel.appendDigit(digit)
                                feedback.playDigit(
                                    digit = digit,
                                    tonesEnabled = settings.dtmfTonesEnabled,
                                    hapticsEnabled = settings.hapticsEnabled,
                                )
                            },
                            onZeroLongPress = {
                                viewModel.replaceLastDigitWithPlus()
                                if (settings.hapticsEnabled) feedback.performLightTick()
                            },
                            onOneLongPressVoicemail = {
                                viewModel.selectTab(ICallTab.RECENTS)
                                viewModel.loadVoicemails()
                            },
                            onSpeedDialLongPress = { speedDigit ->
                                val match = allContacts.firstOrNull { it.speedDialDigit == speedDigit }
                                if (match != null) {
                                    startCall(match.phoneNumber, match)
                                } else {
                                    localNotice = "No contact assigned to Speed Dial $speedDigit"
                                }
                            },
                            onPasteNumber = { pasted ->
                                viewModel.setDialDigits(pasted)
                            },
                            onBackspace = {
                                viewModel.backspaceDigit()
                                if (settings.hapticsEnabled) feedback.performLightTick()
                            },
                            onClearAll = {
                                viewModel.clearDialDigits()
                                if (settings.hapticsEnabled) feedback.performHeavyClick()
                            },
                            onCallClick = { number, contact ->
                                startCall(number, contact)
                            },
                            onAddNumberClick = { number ->
                                viewModel.openNewContactEditor(number)
                            },
                            onOpenSettings = viewModel::openSettings,
                            contentBottomPadding = navBottomPadding,
                            frequentlyCalled = frequentlyCalled,
                            hideCallerIdNextCall = settings.hideCallerIdNextCall,
                            hideCallerIdPrefix = settings.hideCallerIdPrefix,
                            onToggleHideCallerId = {
                                viewModel.updateSettings { it.copy(hideCallerIdNextCall = !it.hideCallerIdNextCall) }
                            },
                            onOpenMedicalId = { openMedicalOrEmergencyInfo() },
                            onOpenSmartSearch = { showSmartSearch = true },
                        )
                    }
                }

                // Dynamic Island Mini-Call Pill when a call is minimized
                AnimatedVisibility(
                    visible = isCallMinimized && activeCalls.isNotEmpty(),
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 6.dp, start = 24.dp, end = 24.dp),
                ) {
                    val topCall = activeCalls.firstOrNull()
                    if (topCall != null) {
                        DynamicIslandCallPill(
                            displayName = topCall.displayName,
                            connectTimeMillis = topCall.connectTimeMillis,
                            isHolding = topCall.isHolding,
                            onExpand = {
                                CallStateManager.setCallMinimized(false)
                                CallLauncher.launchInCall(
                                    context = context,
                                    phoneNumber = topCall.phoneNumber,
                                    callerName = topCall.displayName,
                                    simSlot = topCall.simSlot,
                                    photoUri = topCall.photoUri,
                                )
                            },
                            onEndCall = {
                                CallStateManager.disconnectAllOrPrimary()
                                CallStateManager.clearSimulatedSession(topCall.id, 0)
                                NotificationHelper.cancelOngoingCallNotification(context)
                            },
                        )
                    }
                }

                // Floating Liquid Glass Navigation Bar
                LiquidFloatingNavBar(
                    selectedTab = selectedTab,
                    missedCount = missedCount,
                    onSelectTab = { tab ->
                        if (settings.hapticsEnabled) feedback.performLightTick()
                        viewModel.selectTab(tab)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )

                // Contact Detail Overlay (single-pane or when opened from Favorites/Recents/Contacts)
                if (detailContact != null) {
                    detailContact?.let { contact ->
                        ContactDetailOverlay(
                            contact = contact,
                            callHistory = detailCallHistory,
                            onBack = viewModel::closeContactDetail,
                            showBackButton = true,
                            onCallAudio = { c -> startCall(c.phoneNumber, c, isVideo = false) },
                            onCallVideo = { c -> startCall(c.phoneNumber, c, isVideo = true) },
                            onCarrierCall = { c -> startCarrierCall(c.phoneNumber) },
                            onToggleFavorite = { c -> viewModel.toggleFavorite(c) },
                            onToggleBlocked = { c -> viewModel.toggleContactBlocked(c) },
                            onShareVCard = { c -> viewModel.exportSingleContactVcf(c) },
                            onEditClick = { c -> viewModel.openEditContactEditor(c) },
                            onDeleteClick = { c -> viewModel.deleteContact(c) },
                            onShareQr = { c -> qrShareContact = c },
                            onPinShortcut = { c ->
                                val (_, msg) = ShortcutAndWidgetHelper.pinContactShortcut(context, c)
                                localNotice = msg
                            },
                            onPinWidget = { c ->
                                val (_, msg) = ShortcutAndWidgetHelper.requestPinSingleContactWidget(context, c)
                                localNotice = msg
                            },
                        )
                    }
                }

                if (isSettingsOpen) {
                    SettingsScreen(
                        settings = settings,
                        blockedRules = blockedRules,
                        spamLogs = spamLogs,
                        onBack = {
                            showHealthCheck = false
                            viewModel.closeSettings()
                        },
                        onUpdateSettings = viewModel::updateSettings,
                        onAddBlockRule = viewModel::addBlockRule,
                        onDeleteBlockRule = viewModel::deleteBlockRule,
                        onClearSpamLogs = viewModel::clearSpamLogs,
                        onExportAllVcf = {
                            if (!viewModel.exportAllContactsVcf()) localNotice = "Unable to share vCard"
                        },
                        onImportVcfText = viewModel::importVCardContent,
                        onScanDuplicates = {
                            viewModel.scanDuplicates()
                            showDuplicatesSheet = true
                        },
                        onExportBackupJson = {
                            if (!viewModel.exportBackupJson()) localNotice = "Unable to export backup JSON"
                        },
                        onRestoreBackupJson = viewModel::restoreBackupJson,
                        onClearAllData = viewModel::clearAllData,
                        onRequestRoleIntent = { intent ->
                            runCatching { roleRequestLauncher.launch(intent) }
                        },
                        onNotify = { localNotice = it },
                        onOpenHealthCheck = { showHealthCheck = true },
                        onImportSystemBlocked = viewModel::importSystemBlockedNumbers,
                        onExportBlockedRules = {
                            if (!viewModel.exportBlockedRules()) localNotice = "Unable to export block rules"
                        },
                        onOpenMedicalId = { openMedicalOrEmergencyInfo() },
                        onOpenEncryptedBackup = { showEncryptedExportDialog = true },
                        onPickBackupToPreview = { text ->
                            if (ExportImportHelper.isEncryptedBackup(text)) {
                                pendingEncryptedRawForUnlock = text
                            } else {
                                viewModel.prepareBackupPreview(text, "")
                            }
                        },
                        onCheckBirthdaysNow = viewModel::checkBirthdaysNow,
                    )
                }

                if (isSettingsOpen && showHealthCheck) {
                    HealthCheckScreen(
                        settings = settings,
                        diagnosticsStatus = diagnosticsStatus,
                        isTelecomBound = isTelecomBound,
                        onBack = { showHealthCheck = false },
                        onFixAction = { action -> handleDiagnosticFixAction(action) },
                        onSendTestNotification = { viewModel.sendTestNotification() },
                        onSimulateIncomingCallUi = {
                            CallLauncher.launchInCall(
                                context = context,
                                phoneNumber = "+1 555 019 2700",
                                callerName = "Preview Caller",
                                isIncoming = true,
                                label = "UI Preview",
                                isPreview = true,
                            )
                        },
                    )
                }

                if (!settings.hasCompletedOnboarding) {
                    OnboardingOverlay(
                        onGrantPermissions = { requestOnboardingPermissions() },
                        onSetDefaultDialer = {
                            val roleIntent = RoleAndSystemHelper.buildDefaultDialerRoleIntent(context)
                            if (roleIntent != null) {
                                runCatching { roleRequestLauncher.launch(roleIntent) }
                            } else {
                                localNotice = "iCall 27 is already set as your default dialer"
                            }
                        },
                        onContinue = viewModel::completeOnboarding,
                    )
                }
            }
        }
    }

    if (isContactEditorOpen) {
        AddEditContactSheet(
            editingContact = editingContact,
            prefilledPhone = prefilledPhone,
            existingContacts = allContacts,
            onDismiss = viewModel::closeContactEditor,
            onSave = viewModel::saveContactFull,
        )
    }

    if (isFavoritePickerOpen) {
        FavoritePickerSheet(
            contacts = allContacts,
            onPick = { contact, channel -> viewModel.addFavorite(contact, channel) },
            onDismiss = viewModel::closeFavoritePicker,
        )
    }

    if (showDuplicatesSheet) {
        DuplicatesSheet(
            duplicatePairs = duplicatePairs,
            onMergePair = viewModel::mergeDuplicate,
            onDismiss = { showDuplicatesSheet = false },
        )
    }

    if (showTrashSheet) {
        RecentlyDeletedSheet(
            deletedContacts = deletedContacts,
            onRestore = viewModel::restoreDeletedContact,
            onDeleteForever = viewModel::permanentlyDeleteContact,
            onDismiss = { showTrashSheet = false },
        )
    }

    if (showSmartSearch) {
        UnifiedSmartSearchSheet(
            contacts = allContacts,
            callRecords = callRecords,
            numberTags = numberTags,
            onSelectContact = { contact ->
                viewModel.selectTab(ICallTab.CONTACTS)
                viewModel.openContactDetail(contact)
            },
            onCallNumber = { num, contact -> startCall(num, contact) },
            onEditNumberTag = { num -> tagEditorNumber = num },
            onDismiss = { showSmartSearch = false },
        )
    }

    qrShareContact?.let { contact ->
        QrShareContactSheet(
            contact = contact,
            onShareVCardFile = { viewModel.exportSingleContactVcf(contact) },
            onDismiss = { qrShareContact = null },
        )
    }

    tagEditorNumber?.let { rawNumber ->
        val norm = PhoneNumberHelper.normalizeComparableDigits(rawNumber)
        UnknownNumberTagSheet(
            phoneNumber = rawNumber,
            existingTag = numberTagsMap[norm],
            onSave = { tagLabel, note -> viewModel.saveNumberTag(rawNumber, tagLabel, note) },
            onDelete = { viewModel.deleteNumberTag(rawNumber) },
            onDismiss = { tagEditorNumber = null },
        )
    }

    if (showEncryptedExportDialog) {
        EncryptedBackupExportDialog(
            onShareEncrypted = { pass ->
                showEncryptedExportDialog = false
                if (!viewModel.shareEncryptedBackup(pass)) {
                    localNotice = "Unable to share encrypted backup"
                }
            },
            onSaveToFile = { pass ->
                showEncryptedExportDialog = false
                viewModel.buildEncryptedBackup(pass)
                    .onSuccess { payload ->
                        pendingEncryptedSavePayload = payload
                        saveEncryptedFileLauncher.launch("icall27_backup.enc.json")
                    }
                    .onFailure { err ->
                        localNotice = err.message ?: "Unable to encrypt backup"
                    }
            },
            onDismiss = { showEncryptedExportDialog = false },
        )
    }

    pendingEncryptedRawForUnlock?.let { rawEncrypted ->
        BackupPassphrasePromptDialog(
            onUnlock = { pass ->
                pendingEncryptedRawForUnlock = null
                viewModel.prepareBackupPreview(rawEncrypted, pass)
            },
            onDismiss = { pendingEncryptedRawForUnlock = null },
        )
    }

    pendingBackupPreview?.let { preview ->
        RestoreBackupPreviewSheet(
            preview = preview,
            onApply = viewModel::applyPendingBackup,
            onDismiss = viewModel::dismissBackupPreview,
        )
    }

    if (showMedicalFallbackDialog) {
        val iceContacts = remember(allContacts) {
            allContacts.filter {
                it.groupLabel.equals("Family", ignoreCase = true) ||
                    it.groupLabel.equals("VIP", ignoreCase = true) ||
                    it.isFavorite
            }.take(3)
        }
        AlertDialog(
            onDismissRequest = { showMedicalFallbackDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.LocalHospital, contentDescription = null, tint = IOSRedDark)
                    Text("Emergency & Medical ID")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Android's built-in Emergency Medical Info screen is unavailable on this device. You can quick-dial emergency services or your ICE/Family contacts below.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (iceContacts.isNotEmpty()) {
                        Text("Emergency / Family Contacts", style = MaterialTheme.typography.labelLarge)
                        iceContacts.forEach { contact ->
                            LiquidGlassCard(
                                cornerRadius = 20.dp,
                                onClick = {
                                    showMedicalFallbackDialog = false
                                    startCall(contact.phoneNumber, contact)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(contact.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(contact.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Icon(Icons.Filled.Call, contentDescription = "Call ${contact.fullName}", tint = IOSGreenDark)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        showMedicalFallbackDialog = false
                        CallLauncher.launchEmergencyCall(context, "112")
                    }) { Text("Call 112", color = IOSRedDark) }
                    TextButton(onClick = {
                        showMedicalFallbackDialog = false
                        CallLauncher.launchEmergencyCall(context, "911")
                    }) { Text("Call 911", color = IOSRedDark) }
                }
            },
            dismissButton = {
                TextButton(onClick = { showMedicalFallbackDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    lastCompletedCall?.takeIf { settings.showPostCallScreen }?.let { summary ->
        PostCallSummaryDialog(
            summary = summary,
            onCallBack = { num -> startCall(num, null) },
            onAddContact = { num -> viewModel.openNewContactEditor(num) },
            onDismiss = CallStateManager::consumeLastCompletedCall,
            onRedialWhenFree = { name, num ->
                if (settings.redialWhenFreeEnabled || summary.wasShortOrFailed) {
                    viewModel.startAutoRedial(name, num)
                }
            },
        )
    }

    ussdResultMessage?.let { msg ->
        UssdResultDialog(
            message = msg,
            onDismiss = viewModel::consumeUssdResult,
        )
    }
}

@Composable
private fun DynamicIslandCallPill(
    displayName: String,
    connectTimeMillis: Long,
    isHolding: Boolean,
    onExpand: () -> Unit,
    onEndCall: () -> Unit,
) {
    var elapsedSec by remember(connectTimeMillis) { mutableLongStateOf(0L) }
    LaunchedEffect(connectTimeMillis) {
        while (true) {
            elapsedSec = if (connectTimeMillis > 0L) {
                ((System.currentTimeMillis() - connectTimeMillis) / 1000L).coerceAtLeast(0L)
            } else {
                0L
            }
            delay(1_000L)
        }
    }

    LiquidGlassCard(
        cornerRadius = 30.dp,
        onClick = onExpand,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dynamic_island_call_pill"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(IOSGreenDark),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isHolding) "On Hold" else PhoneNumberHelper.formatDuration(elapsedSec.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = IOSGreenDark,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(IOSRedDark)
                    .clickable(onClick = onEndCall),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = stringResource(R.string.action_end_call),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun BiometricLockOverlay(
    onUnlockClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiquidGlassCard(
            cornerRadius = 30.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp),
                )
                Text(
                    text = "Protected by Biometric Lock",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Verify your fingerprint, face, or device PIN to access call history and contacts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onUnlockClick,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("biometric_unlock_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Unlock", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
