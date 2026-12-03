package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhoneForwarded
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.CryptoHelper
import com.example.util.PhoneNumberHelper

@Composable
fun ContactDetailOverlay(
    contact: ContactEntity,
    callHistory: List<CallRecordEntity>,
    onBack: () -> Unit,
    showBackButton: Boolean = true,
    onCallAudio: (ContactEntity) -> Unit,
    onCallVideo: (ContactEntity) -> Unit,
    onCarrierCall: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onToggleBlocked: (ContactEntity) -> Unit,
    onShareVCard: (ContactEntity) -> Unit,
    onEditClick: (ContactEntity) -> Unit,
    onDeleteClick: (ContactEntity) -> Unit,
    onShareQr: (ContactEntity) -> Unit = {},
    onPinShortcut: (ContactEntity) -> Unit = {},
    onPinWidget: (ContactEntity) -> Unit = {},
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val callColor = if (isDark) IOSGreenDark else IOSGreenLight
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val totalTalkSeconds = remember(callHistory) { callHistory.sumOf { it.durationSeconds } }
    val decryptedNotes = remember(contact.notes) { CryptoHelper.decryptIfNeeded(contact.notes) }

    LiquidBackdrop {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 580.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showBackButton) {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_back_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = { onShareQr(contact) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_qr_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.QrCode2,
                                    contentDescription = "Share Contact QR Code",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }

                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = { onShareVCard(contact) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_share_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = "Share Contact vCard",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }

                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = { onToggleFavorite(contact) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_favorite_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (contact.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                    contentDescription = "Toggle Favorite",
                                    tint = if (contact.isFavorite) IOSAmberWarm else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }

                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = { onEditClick(contact) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("detail_edit_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit Contact",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                ContactAvatar(
                    initials = contact.initials,
                    gradientIndex = contact.avatarGradientIndex,
                    photoUri = contact.photoUri,
                    size = 104.dp,
                    fontSize = 36.sp,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = contact.fullName,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )

                val metaLine = listOf(contact.jobTitle, contact.company, contact.groupLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" • ")
                if (metaLine.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    DetailQuickTile(
                        icon = Icons.AutoMirrored.Filled.Message,
                        label = "Message",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${contact.phoneNumber}"))
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    )
                    DetailQuickTile(
                        icon = Icons.Filled.Call,
                        label = "Call",
                        tint = callColor,
                        onClick = { onCallAudio(contact) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_call_button"),
                    )
                    DetailQuickTile(
                        icon = Icons.Filled.Videocam,
                        label = "Video",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = { onCallVideo(contact) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_video_button"),
                    )
                    DetailQuickTile(
                        icon = Icons.Filled.PhoneForwarded,
                        label = "SIM",
                        tint = MaterialTheme.colorScheme.tertiary,
                        onClick = { onCarrierCall(contact) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("detail_carrier_button"),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        DetailFieldRow(
                            label = "${contact.label}${contact.speedDialDigit?.let { " • Speed Dial #$it" } ?: ""}",
                            value = contact.phoneNumber,
                            valueColor = MaterialTheme.colorScheme.primary,
                            isMonospace = true,
                            onClick = { onCallAudio(contact) },
                        )

                        if (contact.secondaryPhone.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            DetailFieldRow(
                                label = contact.secondaryLabel,
                                value = contact.secondaryPhone,
                                valueColor = MaterialTheme.colorScheme.primary,
                                isMonospace = true,
                                onClick = { onCallAudio(contact.copy(phoneNumber = contact.secondaryPhone)) },
                            )
                        }

                        if (contact.email.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            DetailFieldRow("Email", contact.email)
                        }

                        if (contact.address.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            DetailFieldRow("Address", contact.address)
                        }

                        if (contact.website.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            DetailFieldRow("Website", contact.website)
                        }

                        if (contact.birthday.isNotBlank() || contact.relationship.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            val extra = listOfNotNull(
                                contact.birthday.takeIf { it.isNotBlank() }?.let { "Birthday: $it" },
                                contact.relationship.takeIf { it.isNotBlank() }?.let { "Relation: $it" },
                            ).joinToString(" • ")
                            DetailFieldRow("Personal", extra)
                        }

                        if (decryptedNotes.isNotBlank()) {
                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outline)
                            DetailFieldRow(
                                label = if (CryptoHelper.isEncrypted(contact.notes)) "Notes (Encrypted)" else "Notes",
                                value = decryptedNotes,
                            )
                        }
                    }
                }

                // Per-Contact Call History & Total Talk Time
                if (callHistory.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "${callHistory.size} calls • ${PhoneNumberHelper.formatVerboseDuration(totalTalkSeconds)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            callHistory.take(5).forEach { rec ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${rec.direction.lowercase().replaceFirstChar { it.uppercase() }} • ${PhoneNumberHelper.formatRelativeTimestamp(rec.timestamp)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (rec.durationSeconds > 0) PhoneNumberHelper.formatVerboseDuration(rec.durationSeconds) else "—",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                if (!contact.isMyCard) {
                    Spacer(modifier = Modifier.height(14.dp))

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Home Screen & Sharing", style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                LiquidGlassCard(
                                    cornerRadius = 26.dp,
                                    onClick = { onPinShortcut(contact) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_pin_shortcut_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.AddToHomeScreen, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Add Shortcut", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                                LiquidGlassCard(
                                    cornerRadius = 26.dp,
                                    onClick = { onPinWidget(contact) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("detail_pin_widget_button"),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Filled.Widgets, contentDescription = null, tint = callColor, modifier = Modifier.size(17.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("1×1 Widget", style = MaterialTheme.typography.labelLarge, color = callColor)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        onClick = { onToggleBlocked(contact) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_block_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(19.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (contact.isBlocked) "Unblock Caller" else "Block this Caller",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_delete_button"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 15.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete Contact",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Move to Recently Deleted",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${contact.fullName}?") },
            text = { Text("This contact will stay in Recently Deleted for 30 days before permanent removal.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteClick(contact)
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DetailFieldRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    isMonospace: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = if (onClick != null) Modifier.fillMaxWidth().clickable(onClick = onClick) else Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontFamily = if (isMonospace) SpaceGroteskFontFamily else MaterialTheme.typography.bodyLarge.fontFamily,
            fontWeight = if (isMonospace) FontWeight.Medium else FontWeight.Normal,
            fontSize = if (isMonospace) 19.sp else 16.sp,
            color = valueColor,
        )
    }
}

@Composable
private fun DetailQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        cornerRadius = 30.dp,
        pressedScale = 0.92f,
        onClick = onClick,
        modifier = modifier.height(74.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tint,
            )
        }
    }
}
