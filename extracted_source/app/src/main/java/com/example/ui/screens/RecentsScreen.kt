package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Voicemail
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.CallDirection
import com.example.data.model.CallRecordEntity
import com.example.data.model.NumberTagEntity
import com.example.data.model.SpamCategory
import com.example.ui.components.GlassErrorCard
import com.example.ui.components.GlassLoadingCard
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PermissionExplainerGlassCard
import com.example.ui.components.rememberDensityMetrics
import com.example.ui.components.rememberJellyPressScale
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.IOSRedDark
import com.example.ui.theme.IOSTeal
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaFontFamily
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.CallStatsSummary
import com.example.ui.viewmodel.ListUiState
import com.example.ui.viewmodel.RecentsFilter
import com.example.util.CollapsedCallGroup
import com.example.util.CryptoHelper
import com.example.util.PhoneNumberHelper
import com.example.util.VisualVoicemailHelper
import com.example.util.VoicemailItem
import com.example.worker.ReminderDelayPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentsScreen(
    groupedRecords: List<CollapsedCallGroup>,
    filter: RecentsFilter,
    searchQuery: String,
    editMode: Boolean,
    selectedIds: Set<Long>,
    stats: CallStatsSummary,
    isRefreshing: Boolean,
    errorMessage: String?,
    voicemailState: ListUiState<List<VoicemailItem>>,
    voicemailHelper: VisualVoicemailHelper,
    aiTaskState: AiTaskState,
    onFilterChange: (RecentsFilter) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onToggleEditMode: () -> Unit,
    onToggleSelectIds: (List<Long>) -> Unit,
    onDeleteSelected: () -> Unit,
    onRefreshSync: () -> Unit,
    onGrantCallLogPermission: () -> Unit,
    onCallRecordClick: (CallRecordEntity) -> Unit,
    onDeleteGroup: (List<Long>) -> Unit,
    onClearAllClick: () -> Unit,
    onOpenContactOrCreate: (CallRecordEntity) -> Unit,
    onSaveCallNote: (Long, String) -> Unit,
    onSummarizeNoteWithAi: (CallRecordEntity, String) -> Unit,
    onResetAiState: () -> Unit,
    onBlockNumber: (String, String) -> Unit,
    onReportSpam: (String, String, SpamCategory) -> Unit,
    onExportRecents: (Boolean) -> Unit,
    onLoadVoicemails: () -> Unit,
    contentBottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
    numberTagsMap: Map<String, NumberTagEntity> = emptyMap(),
    onScheduleReminder: (String, String, ReminderDelayPreset) -> Unit = { _, _, _ -> },
    onEditNumberTag: (String) -> Unit = {},
    onOpenSmartSearch: () -> Unit = {},
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val density = rememberDensityMetrics()
    val hasCallLogPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CALL_LOG
    ) == PackageManager.PERMISSION_GRANTED

    var showStatsCard by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showExportMenu by remember { mutableStateOf(false) }
    var showVoicemailSheet by remember { mutableStateOf(false) }
    var inspectedGroup by remember { mutableStateOf<CollapsedCallGroup?>(null) }

    val dayBuckets = remember(groupedRecords) {
        groupedRecords.groupBy { it.dayBucket }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefreshSync,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = contentBottomPadding.calculateBottomPadding() + 30.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "recents_header") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.title_recents),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                onClick = onOpenSmartSearch,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("recents_smart_search_button"),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Search, contentDescription = "Smart Search", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                onClick = {
                                    onLoadVoicemails()
                                    showVoicemailSheet = true
                                },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("recents_voicemail_button"),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Voicemail, contentDescription = "Voicemail", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp))
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                onClick = { showStatsCard = !showStatsCard },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("recents_stats_button"),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Analytics, contentDescription = "Call Statistics", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(19.dp))
                                }
                            }

                            Box {
                                LiquidGlassCard(
                                    cornerRadius = 30.dp,
                                    onClick = { showExportMenu = true },
                                    modifier = Modifier.size(44.dp),
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Share, contentDescription = "Export Calls", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                                    }
                                }
                                DropdownMenu(expanded = showExportMenu, onDismissRequest = { showExportMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Export CSV") },
                                        onClick = { showExportMenu = false; onExportRecents(false) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Export JSON") },
                                        onClick = { showExportMenu = false; onExportRecents(true) },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Sync System Call Log") },
                                        onClick = { showExportMenu = false; onRefreshSync() },
                                    )
                                    if (groupedRecords.isNotEmpty()) {
                                        DropdownMenuItem(
                                            text = { Text("Clear All History", color = MaterialTheme.colorScheme.error) },
                                            onClick = { showExportMenu = false; showClearConfirm = true },
                                        )
                                    }
                                }
                            }

                            if (groupedRecords.isNotEmpty()) {
                                LiquidGlassCard(
                                    cornerRadius = 30.dp,
                                    onClick = {
                                        if (editMode && selectedIds.isNotEmpty()) onDeleteSelected()
                                        else onToggleEditMode()
                                    },
                                    modifier = Modifier
                                        .height(44.dp)
                                        .testTag("recents_edit_button"),
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = when {
                                                editMode && selectedIds.isNotEmpty() -> "Delete (${selectedIds.size})"
                                                editMode -> "Done"
                                                else -> stringResource(R.string.action_edit)
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (editMode && selectedIds.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Search Bar
                item(key = "recents_search") {
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search calls, notes or numbers",
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = TextStyle(
                                        fontFamily = PlusJakartaFontFamily,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clickable { onSearchQueryChange("") },
                                )
                            }
                        }
                    }
                }

                // Multi-Filter Horizontal Glass Strip
                item(key = "recents_filters") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RecentsFilter.entries) { item ->
                            val selected = filter == item
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                shadowElevation = 6.dp,
                                onClick = { onFilterChange(item) },
                                modifier = Modifier
                                    .height(38.dp)
                                    .testTag("recents_filter_${item.name}"),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            else Color.Transparent
                                        )
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                if (showStatsCard) {
                    item(key = "recents_stats_card") {
                        CallStatsGlassCard(stats = stats)
                    }
                }

                if (!hasCallLogPerm) {
                    item(key = "recents_perm_explainer") {
                        PermissionExplainerGlassCard(
                            title = stringResource(R.string.permission_calllog_title),
                            description = stringResource(R.string.permission_calllog_desc),
                            onGrantClick = onGrantCallLogPermission,
                        )
                    }
                }

                if (errorMessage != null) {
                    item(key = "recents_error") {
                        GlassErrorCard(message = errorMessage, onRetry = onRefreshSync)
                    }
                }

                if (isRefreshing && groupedRecords.isEmpty()) {
                    item(key = "recents_loading") {
                        GlassLoadingCard("Syncing recent calls…")
                    }
                }

                if (groupedRecords.isEmpty()) {
                    item(key = "recents_empty") {
                        LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 34.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(44.dp))
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(stringResource(R.string.recents_empty_title), style = MaterialTheme.typography.titleLarge)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    stringResource(R.string.recents_empty_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    dayBuckets.forEach { (dayLabel, dayGroups) ->
                        item(key = "day_header_$dayLabel") {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                            )
                        }

                        item(key = "day_card_$dayLabel") {
                            LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    dayGroups.forEachIndexed { idx, group ->
                                        val norm = PhoneNumberHelper.normalizeComparableDigits(group.primary.phoneNumber)
                                        val numberTag = numberTagsMap[norm]
                                        SwipeableRecentRow(
                                            group = group,
                                            numberTag = numberTag,
                                            rowVerticalPadding = density.rowVerticalPadding,
                                            isDark = isDark,
                                            editMode = editMode,
                                            isSelected = group.groupedIds.any { selectedIds.contains(it) },
                                            onClick = {
                                                if (editMode) onToggleSelectIds(group.groupedIds)
                                                else onCallRecordClick(group.primary)
                                            },
                                            onInfoClick = {
                                                onResetAiState()
                                                inspectedGroup = group
                                            },
                                            onDeleteSwipe = { onDeleteGroup(group.groupedIds) },
                                        )
                                        if (idx < dayGroups.lastIndex) {
                                            HorizontalDivider(
                                                modifier = Modifier.padding(start = 58.dp, end = 16.dp),
                                                thickness = 0.5.dp,
                                                color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f),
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
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear All Recents?") },
            text = { Text("This deletes all recent call entries stored in iCall 27.") },
            confirmButton = {
                TextButton(onClick = { showClearConfirm = false; onClearAllClick() }) {
                    Text("Clear All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }

    inspectedGroup?.let { group ->
        val record = group.primary
        var noteText by remember(record.id) { mutableStateOf(CryptoHelper.decryptIfNeeded(record.note)) }
        var showSpamCategories by remember { mutableStateOf(false) }

        ModalBottomSheet(
            onDismissRequest = { inspectedGroup = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(record.displayName, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${record.phoneNumber} • SIM ${record.simSlot + 1} • ${PhoneNumberHelper.formatFullTimestamp(record.timestamp)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (record.spamReason.isNotBlank()) {
                    Text(
                        text = "Safety Note: ${record.spamReason}",
                        style = MaterialTheme.typography.labelMedium,
                        color = IOSAmberWarm,
                    )
                }

                val recordTag = numberTagsMap[PhoneNumberHelper.normalizeComparableDigits(record.phoneNumber)]
                if (recordTag != null) {
                    LiquidGlassCard(cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Filled.Label, contentDescription = null, tint = IOSAmberWarm, modifier = Modifier.size(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Tag: ${recordTag.tagLabel}", style = MaterialTheme.typography.titleSmall, color = IOSAmberWarm)
                                if (recordTag.note.isNotBlank()) {
                                    Text(recordTag.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        inspectedGroup = null
                        onCallRecordClick(record)
                    }, modifier = Modifier.weight(1f).height(46.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Call Back", style = MaterialTheme.typography.labelLarge, color = IOSGreenDark)
                        }
                    }
                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        inspectedGroup = null
                        onOpenContactOrCreate(record)
                    }, modifier = Modifier.weight(1f).height(46.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = if (record.contactId != null) "View Contact" else "Add Contact",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                // Unknown Number Tagging & Callback Reminders
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = {
                        inspectedGroup = null
                        onEditNumberTag(record.phoneNumber)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("recents_tag_number_button"),
                ) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Label, contentDescription = null, tint = IOSAmberWarm, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (recordTag != null) "Edit Tag & Note (${recordTag.tagLabel})" else "Tag & Note Unknown Number",
                            style = MaterialTheme.typography.labelLarge,
                            color = IOSAmberWarm,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Alarm, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                        Text("Remind Me to Call Back", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReminderDelayPreset.entries.forEach { preset ->
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                onClick = {
                                    onScheduleReminder(record.displayName, record.phoneNumber, preset)
                                    inspectedGroup = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(38.dp)
                                    .testTag("recents_remind_${preset.name}"),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (preset) {
                                            ReminderDelayPreset.FIFTEEN_MINUTES -> "15 min"
                                            ReminderDelayPreset.ONE_HOUR -> "1 hour"
                                            ReminderDelayPreset.TOMORROW_MORNING -> "Tomorrow"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Call Note") },
                    maxLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        onSaveCallNote(record.id, noteText)
                    }, modifier = Modifier.weight(1f).height(44.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Save Note", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        onSummarizeNoteWithAi(record, noteText)
                    }, modifier = Modifier.weight(1f).height(44.dp)) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(6.dp))
                            Text("AI Summary", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                when (aiTaskState) {
                    is AiTaskState.Loading -> GlassLoadingCard("Generating AI call summary…")
                    is AiTaskState.Success -> {
                        LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                            Text(aiTaskState.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(14.dp))
                        }
                    }
                    is AiTaskState.Error -> GlassErrorCard(aiTaskState.message)
                    AiTaskState.Idle -> {
                        if (record.aiSummary.isNotBlank()) {
                            LiquidGlassCard(cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
                                Text("Saved Summary: ${record.aiSummary}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(14.dp))
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        onBlockNumber(record.phoneNumber, record.displayName)
                        inspectedGroup = null
                    }, modifier = Modifier.weight(1f).height(44.dp)) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Block", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        }
                    }

                    LiquidGlassCard(cornerRadius = 30.dp, onClick = {
                        showSpamCategories = !showSpamCategories
                    }, modifier = Modifier.weight(1f).height(44.dp)) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Report, contentDescription = null, tint = IOSAmberWarm, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Report Spam", style = MaterialTheme.typography.labelLarge, color = IOSAmberWarm)
                        }
                    }
                }

                if (showSpamCategories) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SpamCategory.entries) { cat ->
                            LiquidGlassCard(cornerRadius = 24.dp, onClick = {
                                onReportSpam(record.phoneNumber, record.displayName, cat)
                                inspectedGroup = null
                            }) {
                                Text(cat.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showVoicemailSheet) {
        var playingId by remember { mutableStateOf<Long?>(null) }
        var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

        ModalBottomSheet(
            onDismissRequest = {
                voicemailHelper.stop()
                showVoicemailSheet = false
            },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.title_voicemail), style = MaterialTheme.typography.titleLarge)
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        onClick = {
                            playbackSpeed = when (playbackSpeed) {
                                1.0f -> 1.5f
                                1.5f -> 2.0f
                                else -> 1.0f
                            }
                            voicemailHelper.setPlaybackSpeed(playbackSpeed)
                        },
                    ) {
                        Text("${playbackSpeed}x", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                    }
                }

                when (voicemailState) {
                    is ListUiState.Loading -> GlassLoadingCard("Checking carrier voicemail…")
                    is ListUiState.Error -> GlassErrorCard(voicemailState.message, onRetry = onLoadVoicemails)
                    is ListUiState.Success -> {
                        if (voicemailState.data.isEmpty()) {
                            LiquidGlassCard(cornerRadius = 28.dp, modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Icon(Icons.Filled.Voicemail, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
                                    Spacer(Modifier.height(10.dp))
                                    Text("No Carrier Voicemails", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Carrier Visual Voicemails will appear here when iCall 27 is set as Default Phone App.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(voicemailState.data, key = { it.id }) { vm ->
                                    val isPlaying = playingId == vm.id
                                    LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            LiquidGlassCard(
                                                cornerRadius = 24.dp,
                                                onClick = {
                                                    if (isPlaying) {
                                                        voicemailHelper.stop()
                                                        playingId = null
                                                    } else if (vm.contentUri != null) {
                                                        val ok = voicemailHelper.play(vm.contentUri, playbackSpeed) {
                                                            playingId = null
                                                        }
                                                        if (ok) playingId = vm.id
                                                    }
                                                },
                                                modifier = Modifier.size(44.dp),
                                            ) {
                                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                                        contentDescription = if (isPlaying) "Stop" else "Play",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(vm.number, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    text = "${PhoneNumberHelper.formatVerboseDuration(vm.durationSeconds.toInt())} • ${PhoneNumberHelper.formatRelativeTimestamp(vm.timestamp)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (vm.transcription.isNotBlank()) {
                                                    Text(vm.transcription, style = MaterialTheme.typography.bodySmall, maxLines = 2)
                                                }
                                            }
                                        }
                                    }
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
private fun CallStatsGlassCard(stats: CallStatsSummary) {
    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Call Statistics", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = PhoneNumberHelper.formatVerboseDuration(stats.totalSeconds),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                StatPill("Total", "${stats.totalCalls}", MaterialTheme.colorScheme.onSurface)
                StatPill("Out", "${stats.outgoingCount}", IOSGreenDark)
                StatPill("In", "${stats.incomingCount}", MaterialTheme.colorScheme.primary)
                StatPill("Missed", "${stats.missedCount}", IOSRedDark)
                StatPill("Spam", "${stats.blockedOrScreenedCount}", IOSAmberWarm)
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableRecentRow(
    group: CollapsedCallGroup,
    numberTag: NumberTagEntity?,
    rowVerticalPadding: Dp,
    isDark: Boolean,
    editMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onInfoClick: () -> Unit,
    onDeleteSwipe: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDeleteSwipe()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (isSwiping) IOSRedDark.copy(alpha = 0.88f) else Color.Transparent)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                if (isSwiping) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = Color.White)
                }
            }
        },
        content = {
            val record = group.primary
            val isMissed = record.direction == CallDirection.MISSED.name
            val isOutgoing = record.direction == CallDirection.OUTGOING.name
            val isBlockedOrScreened = record.direction == CallDirection.BLOCKED.name || record.direction == CallDirection.SCREENED.name
            val rowInteraction = remember { MutableInteractionSource() }
            val rowScale = rememberJellyPressScale(rowInteraction, pressedScale = 0.975f)

            val directionIcon = when {
                isBlockedOrScreened -> Icons.Filled.Shield
                isMissed -> Icons.AutoMirrored.Filled.CallMissed
                isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                else -> Icons.AutoMirrored.Filled.CallReceived
            }

            val iconTint = when {
                isBlockedOrScreened -> IOSAmberWarm
                isMissed -> MaterialTheme.colorScheme.error
                isOutgoing -> if (isDark) IOSGreenDark else IOSGreenLight
                else -> MaterialTheme.colorScheme.primary
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Transparent)
                    .graphicsLayer {
                        scaleX = rowScale
                        scaleY = rowScale
                    }
                    .clickable(
                        interactionSource = rowInteraction,
                        indication = ripple(bounded = true),
                        onClick = onClick,
                    )
                    .padding(horizontal = 16.dp, vertical = rowVerticalPadding)
                    .testTag("recent_row_${record.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (editMode) {
                    Icon(
                        imageVector = if (isSelected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                        contentDescription = "Select",
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 10.dp),
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(iconTint.copy(alpha = if (isDark) 0.16f else 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = directionIcon,
                        contentDescription = record.direction,
                        tint = iconTint,
                        modifier = Modifier.size(17.dp),
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    val countSuffix = if (group.count > 1) " (${group.count})" else ""
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "${record.displayName}$countSuffix",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isMissed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (numberTag != null && numberTag.tagLabel.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(IOSAmberWarm.copy(alpha = 0.18f))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = numberTag.tagLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IOSAmberWarm,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val detailParts = buildList {
                        add(record.locationLabel)
                        if (record.durationSeconds > 0) add(PhoneNumberHelper.formatVerboseDuration(record.durationSeconds))
                        if (isMissed) add("Missed")
                        if (record.spamScore >= 60) add("Spam ${record.spamScore}%")
                        if (record.simSlot > 0) add("SIM ${record.simSlot + 1}")
                        if (numberTag != null && numberTag.note.isNotBlank()) add(numberTag.note)
                    }
                    Text(
                        text = detailParts.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = PhoneNumberHelper.formatRelativeTimestamp(record.timestamp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.width(2.dp))

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(onClick = onInfoClick)
                        .testTag("recent_info_${record.id}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Details for ${record.displayName}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
    )
}
