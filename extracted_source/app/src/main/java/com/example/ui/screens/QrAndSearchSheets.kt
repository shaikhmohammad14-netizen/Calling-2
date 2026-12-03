package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.data.model.NumberTagEntity
import com.example.data.repository.PhoneRepository
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSGreenDark
import com.example.util.BackupPreviewSummary
import com.example.util.CryptoHelper
import com.example.util.ExportImportHelper
import com.example.util.QrCodeHelper

private val presetTagLabels = listOf("Delivery", "Bank", "Doctor", "Courier", "Support", "Office")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrShareContactSheet(
    contact: ContactEntity,
    onShareVCardFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val vcard = remember(contact) { ExportImportHelper.contactToVCard(contact) }
    val qrBitmap = remember(vcard) { QrCodeHelper.generateQrBitmap(vcard, sizePx = 640) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .testTag("qr_share_sheet"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Share Contact QR",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "${contact.fullName} • ${contact.phoneNumber}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (qrBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(230.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        bitmap = qrBitmap,
                        contentDescription = "vCard QR Code for ${contact.fullName}",
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else {
                Text(
                    text = "Unable to generate QR bitmap for this contact.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            LiquidGlassCard(
                cornerRadius = 30.dp,
                onClick = {
                    onShareVCardFile()
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Share .vcf Contact Card", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnifiedSmartSearchSheet(
    contacts: List<ContactEntity>,
    callRecords: List<CallRecordEntity>,
    numberTags: List<NumberTagEntity>,
    onSelectContact: (ContactEntity) -> Unit,
    onCallNumber: (String, ContactEntity?) -> Unit,
    onEditNumberTag: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, contacts, callRecords, numberTags) {
        PhoneRepository.searchAllUnified(query, contacts, callRecords, numberTags)
    }
    val highlightColor = MaterialTheme.colorScheme.primary

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("unified_search_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Smart Search", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search contacts, recents, notes, or tags") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear",
                            modifier = Modifier.clickable { query = "" },
                        )
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unified_search_input"),
            )

            LazyColumn(
                modifier = Modifier.heightIn(min = 240.dp, max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                if (query.isBlank()) {
                    item(key = "hint") {
                        Text(
                            text = "Matches across saved Contacts, Recents call logs & AI summaries, Contact Notes, and Unknown Number Tags.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                } else if (
                    results.contacts.isEmpty() &&
                    results.callRecords.isEmpty() &&
                    results.numberTags.isEmpty() &&
                    results.notesMatches.isEmpty()
                ) {
                    item(key = "empty") {
                        Text(
                            text = "No matches for \"$query\".",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 18.dp),
                        )
                    }
                } else {
                    if (results.contacts.isNotEmpty()) {
                        item(key = "sec_contacts") {
                            SearchSectionLabel("Contacts (${results.contacts.size})")
                        }
                        items(results.contacts, key = { "c_${it.id}" }) { contact ->
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                onClick = {
                                    onDismiss()
                                    onSelectContact(contact)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ContactAvatar(contact.initials, contact.avatarGradientIndex, size = 38.dp, fontSize = 14.sp, photoUri = contact.photoUri)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = highlightMatch(contact.fullName, query, highlightColor),
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = highlightMatch(contact.phoneNumber, query, highlightColor),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call",
                                        tint = IOSGreenDark,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable {
                                                onDismiss()
                                                onCallNumber(contact.phoneNumber, contact)
                                            },
                                    )
                                }
                            }
                        }
                    }

                    if (results.numberTags.isNotEmpty()) {
                        item(key = "sec_tags") {
                            SearchSectionLabel("Unknown Number Tags (${results.numberTags.size})")
                        }
                        items(results.numberTags, key = { "t_${it.normalizedNumber}" }) { tag ->
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                onClick = {
                                    onDismiss()
                                    onEditNumberTag(tag.rawNumber)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Label, contentDescription = null, tint = IOSAmberWarm, modifier = Modifier.size(22.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = highlightMatch("${tag.tagLabel} • ${tag.rawNumber}", query, highlightColor),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        if (tag.note.isNotBlank()) {
                                            Text(
                                                text = highlightMatch(tag.note, query, highlightColor),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = "Call",
                                        tint = IOSGreenDark,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable {
                                                onDismiss()
                                                onCallNumber(tag.rawNumber, null)
                                            },
                                    )
                                }
                            }
                        }
                    }

                    if (results.notesMatches.isNotEmpty()) {
                        item(key = "sec_notes") {
                            SearchSectionLabel("Contact Notes (${results.notesMatches.size})")
                        }
                        items(results.notesMatches, key = { "n_${it.id}" }) { contact ->
                            val plainNote = CryptoHelper.decryptIfNeeded(contact.notes)
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                onClick = {
                                    onDismiss()
                                    onSelectContact(contact)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(contact.fullName, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = highlightMatch(plainNote, query, highlightColor),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (results.callRecords.isNotEmpty()) {
                        item(key = "sec_recents") {
                            SearchSectionLabel("Recent Calls (${results.callRecords.size})")
                        }
                        items(results.callRecords, key = { "r_${it.id}" }) { rec ->
                            val recNote = CryptoHelper.decryptIfNeeded(rec.note)
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                onClick = {
                                    onDismiss()
                                    onCallNumber(rec.phoneNumber, null)
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = highlightMatch(rec.displayName, query, highlightColor),
                                            style = MaterialTheme.typography.titleSmall,
                                        )
                                        Text(
                                            text = highlightMatch(
                                                listOf(rec.phoneNumber, recNote, rec.aiSummary)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" • "),
                                                query,
                                                highlightColor,
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UnknownNumberTagSheet(
    phoneNumber: String,
    existingTag: NumberTagEntity?,
    onSave: (tagLabel: String, note: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var tagLabel by remember(existingTag) { mutableStateOf(existingTag?.tagLabel.orEmpty()) }
    var note by remember(existingTag) { mutableStateOf(existingTag?.note.orEmpty()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .testTag("unknown_number_tag_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Tag Unknown Number", style = MaterialTheme.typography.titleLarge)
            Text(phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presetTagLabels.forEach { preset ->
                    val selected = tagLabel.equals(preset, ignoreCase = true)
                    LiquidGlassCard(
                        cornerRadius = 22.dp,
                        onClick = { tagLabel = preset },
                    ) {
                        Box(
                            modifier = Modifier
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = tagLabel,
                onValueChange = { tagLabel = it },
                label = { Text("Tag Label (e.g. Delivery, Bank, Doctor)") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note for this number") },
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existingTag != null) {
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Remove", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = {
                        onSave(tagLabel, note)
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.action_save), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
fun EncryptedBackupExportDialog(
    onShareEncrypted: (passphrase: String) -> Unit,
    onSaveToFile: (passphrase: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = passphrase.trim().length >= 4 && passphrase == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Encrypted Backup")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Wraps settings, favorites, block rules, unknown tags, and notes with AES-256-GCM using your passphrase.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase (min 4 chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Row {
                TextButton(enabled = valid, onClick = { onShareEncrypted(passphrase.trim()) }) {
                    Text("Share")
                }
                TextButton(enabled = valid, onClick = { onSaveToFile(passphrase.trim()) }) {
                    Text("Save File")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
fun BackupPassphrasePromptDialog(
    onUnlock: (passphrase: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unlock Encrypted Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Enter the passphrase used when this backup was created.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = passphrase.isNotBlank(), onClick = { onUnlock(passphrase.trim()) }) {
                Text("Preview")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestoreBackupPreviewSheet(
    preview: BackupPreviewSummary,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp)
                .testTag("restore_backup_preview_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Restore Backup Preview", style = MaterialTheme.typography.titleLarge)
            Text(
                text = if (preview.wasEncrypted) "Unlocked AES-256-GCM backup" else "Unencrypted JSON backup",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PreviewCountRow("Favorites to pin", "${preview.favoriteCount}")
                    PreviewCountRow("Block rules to import", "${preview.blockedRuleCount}")
                    PreviewCountRow("Unknown number tags", "${preview.numberTagCount}")
                    PreviewCountRow("Contact notes to restore", "${preview.contactNoteCount}")
                    PreviewCountRow("Appearance & theme prefs", if (preview.hasThemeSettings) "Included" else "Defaults")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelLarge)
                    }
                }
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onApply,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Apply Restore", style = MaterialTheme.typography.labelLarge, color = IOSGreenDark)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewCountRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun SearchSectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
    )
}

private fun highlightMatch(fullText: String, query: String, highlightColor: Color): AnnotatedString {
    val q = query.trim()
    val idx = if (q.isNotEmpty()) fullText.indexOf(q, ignoreCase = true) else -1
    return buildAnnotatedString {
        if (idx >= 0) {
            append(fullText.substring(0, idx))
            withStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold)) {
                append(fullText.substring(idx, idx + q.length))
            }
            append(fullText.substring(idx + q.length))
        } else {
            append(fullText)
        }
    }
}
