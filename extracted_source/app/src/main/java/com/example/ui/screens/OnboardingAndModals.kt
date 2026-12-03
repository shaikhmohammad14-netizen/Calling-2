package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.MergeType
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ContactEntity
import com.example.data.repository.DuplicateContactPair
import com.example.service.LastCompletedCallSummary
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.IOSIndigo
import com.example.ui.theme.IOSRedDark
import com.example.ui.theme.LocalIsDarkTheme
import com.example.util.PhoneNumberHelper

@Composable
fun OnboardingOverlay(
    onGrantPermissions: () -> Unit,
    onSetDefaultDialer: () -> Unit,
    onContinue: () -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val green = if (isDark) IOSGreenDark else IOSGreenLight

    LiquidBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = "Welcome to iCall 27",
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = "Private, tactile Liquid Glass calling built on native Android Telecom.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OnboardingFeatureCard(
                    icon = Icons.Filled.PhoneAndroid,
                    tint = accent,
                    title = "1. Default Phone & Telecom",
                    subtitle = "Place, answer, hold, merge, and route calls over earpiece, speaker, or Bluetooth seamlessly.",
                )
                OnboardingFeatureCard(
                    icon = Icons.Filled.Shield,
                    tint = IOSIndigo,
                    title = "2. Local-First Privacy",
                    subtitle = "Contacts, call logs, and heuristic spam blocking stay on your device unless you explicitly opt in to online AI.",
                )
                OnboardingFeatureCard(
                    icon = Icons.Filled.Contacts,
                    tint = green,
                    title = "3. Smart T9 & A–Z Contacts",
                    subtitle = "Instant T9 keypad search, dual-SIM quick switch, vCard backup, and 30-day contact recovery.",
                )

                Spacer(Modifier.height(6.dp))

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onGrantPermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_grant_permissions"),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Grant Phone & Contacts Permissions", style = MaterialTheme.typography.titleSmall, color = accent)
                    }
                }

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onSetDefaultDialer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("onboarding_default_dialer"),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Set iCall 27 as Default Phone App", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onContinue,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("onboarding_continue"),
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Start Using iCall 27", style = MaterialTheme.typography.titleMedium, color = green)
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
) {
    LiquidGlassCard(cornerRadius = 30.dp, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun PostCallSummaryDialog(
    summary: LastCompletedCallSummary,
    onCallBack: (String) -> Unit,
    onAddContact: (String) -> Unit,
    onDismiss: () -> Unit,
    onRedialWhenFree: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val green = if (LocalIsDarkTheme.current) IOSGreenDark else IOSGreenLight
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = summary.displayName.ifBlank { summary.phoneNumber },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Call ended • ${PhoneNumberHelper.formatDuration(summary.durationSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = PhoneNumberHelper.formatDisplayNumber(summary.phoneNumber),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassCard(
                        cornerRadius = 24.dp,
                        onClick = {
                            onDismiss()
                            onCallBack(summary.phoneNumber)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("post_call_again_button"),
                    ) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Call, contentDescription = null, tint = green, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (summary.wasShortOrFailed) "Call Again" else stringResource(R.string.action_call),
                                style = MaterialTheme.typography.labelLarge,
                                color = green,
                            )
                        }
                    }
                    LiquidGlassCard(
                        cornerRadius = 24.dp,
                        onClick = {
                            val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${summary.phoneNumber}"))
                            runCatching { context.startActivity(smsIntent) }
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                    ) {
                        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.action_message), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (summary.wasShortOrFailed && summary.phoneNumber.isNotBlank()) {
                    LiquidGlassCard(
                        cornerRadius = 24.dp,
                        onClick = {
                            onRedialWhenFree(summary.displayName, summary.phoneNumber)
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("post_call_redial_when_free"),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Redial When Free (Max 3 Tries)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onAddContact(summary.phoneNumber)
            }) { Text(stringResource(R.string.action_add_to_contacts)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}

@Composable
fun UssdResultDialog(
    message: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Carrier / USSD Response") },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("OK") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicatesSheet(
    duplicatePairs: List<DuplicateContactPair>,
    onMergePair: (DuplicateContactPair) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Duplicate Contacts (${duplicatePairs.size})", style = MaterialTheme.typography.titleLarge)
            if (duplicatePairs.isEmpty()) {
                Text(
                    "No duplicate phone numbers detected in your contacts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(duplicatePairs, key = { "${it.primary.id}_${it.duplicate.id}" }) { pair ->
                        LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${pair.primary.fullName} + ${pair.duplicate.fullName}", style = MaterialTheme.typography.titleSmall)
                                    Text(pair.primary.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onMergePair(pair) }) {
                                    Icon(Icons.Filled.MergeType, contentDescription = "Merge", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Merge")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedSheet(
    deletedContacts: List<ContactEntity>,
    onRestore: (ContactEntity) -> Unit,
    onDeleteForever: (ContactEntity) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Recently Deleted (30-Day Trash)", style = MaterialTheme.typography.titleLarge)
            if (deletedContacts.isEmpty()) {
                Text(
                    "Trash is empty. Deleted contacts stay recoverable here for 30 days.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                ) {
                    items(deletedContacts, key = { it.id }) { contact ->
                        LiquidGlassCard(cornerRadius = 26.dp, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ContactAvatar(
                                    initials = contact.initials,
                                    gradientIndex = contact.avatarGradientIndex,
                                    photoUri = contact.photoUri,
                                    size = 40.dp,
                                    fontSize = 14.sp,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(contact.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(contact.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = { onRestore(contact) }) {
                                    Icon(Icons.Filled.Restore, contentDescription = "Restore")
                                }
                                TextButton(onClick = { onDeleteForever(contact) }) {
                                    Icon(Icons.Filled.DeleteForever, contentDescription = "Delete forever", tint = IOSRedDark)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
