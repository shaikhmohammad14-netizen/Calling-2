package com.example.ui.screens

import android.app.Activity
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContactEntity
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidGlassCard
import com.example.util.CryptoHelper
import com.example.util.PhoneNumberHelper
import com.example.util.RoleAndSystemHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditContactSheet(
    editingContact: ContactEntity?,
    prefilledPhone: String,
    existingContacts: List<ContactEntity>,
    onDismiss: () -> Unit,
    onSave: (ContactEntity) -> Unit,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var firstName by remember(editingContact) { mutableStateOf(editingContact?.firstName.orEmpty()) }
    var lastName by remember(editingContact) { mutableStateOf(editingContact?.lastName.orEmpty()) }
    var nickname by remember(editingContact) { mutableStateOf(editingContact?.nickname.orEmpty()) }
    var phone by remember(editingContact, prefilledPhone) {
        mutableStateOf(editingContact?.phoneNumber ?: prefilledPhone)
    }
    var label by remember(editingContact) { mutableStateOf(editingContact?.label ?: "Mobile") }
    var secondaryPhone by remember(editingContact) { mutableStateOf(editingContact?.secondaryPhone.orEmpty()) }
    var secondaryLabel by remember(editingContact) { mutableStateOf(editingContact?.secondaryLabel ?: "Work") }
    var company by remember(editingContact) { mutableStateOf(editingContact?.company.orEmpty()) }
    var jobTitle by remember(editingContact) { mutableStateOf(editingContact?.jobTitle.orEmpty()) }
    var email by remember(editingContact) { mutableStateOf(editingContact?.email.orEmpty()) }
    var address by remember(editingContact) { mutableStateOf(editingContact?.address.orEmpty()) }
    var website by remember(editingContact) { mutableStateOf(editingContact?.website.orEmpty()) }
    var birthday by remember(editingContact) { mutableStateOf(editingContact?.birthday.orEmpty()) }
    var relationship by remember(editingContact) { mutableStateOf(editingContact?.relationship.orEmpty()) }
    var groupLabel by remember(editingContact) { mutableStateOf(editingContact?.groupLabel ?: "Personal") }
    var photoUri by remember(editingContact) { mutableStateOf(editingContact?.photoUri) }
    var ringtoneUri by remember(editingContact) { mutableStateOf(editingContact?.ringtoneUri) }
    var vibrationPattern by remember(editingContact) { mutableStateOf(editingContact?.vibrationPattern ?: "Default") }
    var preferredSimSlot by remember(editingContact) { mutableIntStateOf(editingContact?.preferredSimSlot ?: -1) }
    var speedDialDigit by remember(editingContact) { mutableStateOf(editingContact?.speedDialDigit) }
    var notes by remember(editingContact) {
        mutableStateOf(CryptoHelper.decryptIfNeeded(editingContact?.notes.orEmpty()))
    }
    var duplicateWarningContact by remember { mutableStateOf<ContactEntity?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            photoUri = uri.toString()
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val picked = res.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            ringtoneUri = picked?.toString()
        }
    }

    fun buildDraft(): ContactEntity {
        val base = editingContact ?: ContactEntity(
            firstName = "",
            lastName = "",
            phoneNumber = "",
            avatarGradientIndex = (firstName.hashCode() + phone.hashCode()) and 0x7FFFFFFF,
        )
        return base.copy(
            firstName = firstName.trim().ifEmpty { phone.trim() },
            lastName = lastName.trim(),
            nickname = nickname.trim(),
            phoneNumber = phone.trim(),
            label = label.ifBlank { "Mobile" },
            secondaryPhone = secondaryPhone.trim(),
            secondaryLabel = secondaryLabel.ifBlank { "Work" },
            company = company.trim(),
            jobTitle = jobTitle.trim(),
            email = email.trim(),
            address = address.trim(),
            website = website.trim(),
            birthday = birthday.trim(),
            relationship = relationship.trim(),
            groupLabel = groupLabel,
            photoUri = photoUri,
            ringtoneUri = ringtoneUri,
            vibrationPattern = vibrationPattern,
            preferredSimSlot = preferredSimSlot,
            speedDialDigit = speedDialDigit,
            notes = notes.trim(),
        )
    }

    fun attemptSave() {
        val draft = buildDraft()
        if (draft.phoneNumber.isBlank() && draft.firstName.isBlank()) return
        val norm = PhoneNumberHelper.normalizeComparableDigits(draft.phoneNumber)
        val duplicate = if (editingContact == null && norm.length >= 6) {
            existingContacts.firstOrNull {
                PhoneNumberHelper.normalizeComparableDigits(it.phoneNumber) == norm
            }
        } else null

        if (duplicate != null) {
            duplicateWarningContact = duplicate
        } else {
            onSave(draft)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel")
                    }
                }

                Text(
                    text = if (editingContact == null) "New Contact" else "Edit Contact",
                    style = MaterialTheme.typography.titleLarge,
                )

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = { attemptSave() },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("editor_save_button"),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = "Save",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Photo Picker via Android PickVisualMedia (zero broad storage permissions)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContactAvatar(
                    initials = (firstName.firstOrNull()?.uppercaseChar()?.toString() ?: "#"),
                    gradientIndex = editingContact?.avatarGradientIndex ?: 0,
                    photoUri = photoUri,
                    size = 76.dp,
                    fontSize = 26.sp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.height(48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = "Choose photo", modifier = Modifier.size(18.dp))
                        Text(if (photoUri == null) "Add Photo" else "Change Photo", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            OutlinedTextField(
                value = firstName,
                onValueChange = { firstName = it },
                label = { Text("First name") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_first_name"),
            )
            OutlinedTextField(
                value = lastName,
                onValueChange = { lastName = it },
                label = { Text("Last name") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = nickname,
                onValueChange = { nickname = it },
                label = { Text("Nickname") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Primary phone") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_phone"),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Mobile", "iPhone", "Work", "Home")) { option ->
                    val selected = label == option
                    ChoicePill(option, selected) { label = option }
                }
            }

            OutlinedTextField(
                value = secondaryPhone,
                onValueChange = { secondaryPhone = it },
                label = { Text("Secondary phone") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = company,
                onValueChange = { company = it },
                label = { Text("Company") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = jobTitle,
                onValueChange = { jobTitle = it },
                label = { Text("Job title") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Address") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = website,
                onValueChange = { website = it },
                label = { Text("Website") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = birthday,
                    onValueChange = { birthday = it },
                    label = { Text("Birthday") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = relationship,
                    onValueChange = { relationship = it },
                    label = { Text("Relationship") },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.weight(1f),
                )
            }

            Text("Group", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("Personal", "Work", "VIP", "Family")) { grp ->
                    ChoicePill(grp, groupLabel == grp) { groupLabel = grp }
                }
            }

            Text("Preferred SIM", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ChoicePill("Auto", preferredSimSlot == -1) { preferredSimSlot = -1 }
                ChoicePill("SIM 1", preferredSimSlot == 0) { preferredSimSlot = 0 }
                ChoicePill("SIM 2", preferredSimSlot == 1) { preferredSimSlot = 1 }
            }

            Text("Speed Dial (Long-Press Key)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { ChoicePill("None", speedDialDigit == null) { speedDialDigit = null } }
                items((2..9).toList()) { digit ->
                    ChoicePill("#$digit", speedDialDigit == digit) { speedDialDigit = digit }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = { ringtoneLauncher.launch(RoleAndSystemHelper.buildRingtonePickerIntent(ringtoneUri)) },
                    modifier = Modifier.height(48.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(Icons.Filled.MusicNote, contentDescription = "Ringtone", modifier = Modifier.size(18.dp))
                        Text(
                            text = if (ringtoneUri == null) "Default Ringtone" else "Custom Ringtone",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("Default", "Pulse", "Gentle")) { vib ->
                        ChoicePill(vib, vibrationPattern == vib) { vibrationPattern = vib }
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes") },
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    duplicateWarningContact?.let { existing ->
        AlertDialog(
            onDismissRequest = { duplicateWarningContact = null },
            title = { Text("Similar Number Exists") },
            text = { Text("${existing.fullName} already uses ${existing.phoneNumber}. Save anyway?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicateWarningContact = null
                        onSave(buildDraft())
                    }
                ) { Text("Save Anyway") }
            },
            dismissButton = {
                TextButton(onClick = { duplicateWarningContact = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    LiquidGlassCard(
        cornerRadius = 30.dp,
        onClick = onClick,
        modifier = Modifier.height(40.dp),
    ) {
        Box(
            modifier = Modifier
                .background(
                    if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    else Color.Transparent
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
