package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ContactEntity
import com.example.data.model.FavoriteChannel
import com.example.data.repository.FrequentCallerSummary
import com.example.ui.components.ContactAvatar
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.rememberDensityMetrics
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.LocalIsDarkTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritesScreen(
    favorites: List<ContactEntity>,
    onCallFavorite: (ContactEntity) -> Unit,
    onFavoriteInfoClick: (ContactEntity) -> Unit,
    onRemoveFavorite: (ContactEntity) -> Unit,
    onReorderFavorites: (List<ContactEntity>) -> Unit,
    onAddFavoriteClick: () -> Unit,
    contentBottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
    frequentlyCalled: List<FrequentCallerSummary> = emptyList(),
    onCallFrequent: (FrequentCallerSummary) -> Unit = {},
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val density = rememberDensityMetrics()
    var isReorderMode by remember { mutableStateOf(false) }
    var actionTarget by remember { mutableStateOf<ContactEntity?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 8.dp,
                bottom = contentBottomPadding.calculateBottomPadding() + 30.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "favorites_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.title_favorites),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (favorites.size > 1) {
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                onClick = { isReorderMode = !isReorderMode },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("favorites_reorder_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = "Reorder Favorites",
                                        tint = if (isReorderMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = onAddFavoriteClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("favorites_add_button"),
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Add Favorite",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (favorites.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "favorites_empty") {
                    LiquidGlassCard(
                        cornerRadius = 30.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 34.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.StarOutline,
                                contentDescription = null,
                                tint = IOSAmberWarm,
                                modifier = Modifier.size(48.dp),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.favorites_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.favorites_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                onClick = onAddFavoriteClick,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Box(Modifier.padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                                    Text("Add Favorite", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            } else {
                itemsIndexed(favorites, key = { _, item -> item.id }) { index, contact ->
                    FavoriteGlassTile(
                        contact = contact,
                        isDark = isDark,
                        isReorderMode = isReorderMode,
                        canMoveEarlier = index > 0,
                        canMoveLater = index < favorites.lastIndex,
                        onMoveEarlier = {
                            if (index > 0) {
                                val next = favorites.toMutableList()
                                val item = next.removeAt(index)
                                next.add(index - 1, item)
                                onReorderFavorites(next)
                            }
                        },
                        onMoveLater = {
                            if (index < favorites.lastIndex) {
                                val next = favorites.toMutableList()
                                val item = next.removeAt(index)
                                next.add(index + 1, item)
                                onReorderFavorites(next)
                            }
                        },
                        onClick = { onCallFavorite(contact) },
                        onLongClick = { actionTarget = contact },
                        onInfoClick = { onFavoriteInfoClick(contact) },
                    )
                }
            }

            if (frequentlyCalled.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "frequently_called_section") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = density.sectionSpacing),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.TrendingUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Frequently Called (90 Days)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.testTag("favorites_frequent_strip"),
                        ) {
                            items(frequentlyCalled, key = { it.normalizedNumber }) { freq ->
                                LiquidGlassCard(
                                    cornerRadius = 26.dp,
                                    onClick = { onCallFrequent(freq) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ContactAvatar(
                                            initials = freq.contact?.initials ?: freq.displayName.take(2).uppercase(),
                                            gradientIndex = freq.contact?.avatarGradientIndex ?: freq.normalizedNumber.hashCode(),
                                            photoUri = freq.contact?.photoUri,
                                            size = 34.dp,
                                            fontSize = 12.sp,
                                        )
                                        Column {
                                            Text(
                                                text = freq.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${freq.callCount} call${if (freq.callCount == 1) "" else "s"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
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

    actionTarget?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { actionTarget = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(target.fullName, style = MaterialTheme.typography.titleLarge)
                Text(target.phoneNumber, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FavoriteActionRow(Icons.Filled.Call, "Call", if (isDark) IOSGreenDark else IOSGreenLight) {
                    actionTarget = null
                    onCallFavorite(target)
                }
                FavoriteActionRow(Icons.AutoMirrored.Filled.Message, "Message", MaterialTheme.colorScheme.primary) {
                    actionTarget = null
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${target.phoneNumber}")))
                    }
                }
                FavoriteActionRow(Icons.Filled.Star, "Contact Card", IOSAmberWarm) {
                    actionTarget = null
                    onFavoriteInfoClick(target)
                }
                FavoriteActionRow(Icons.Filled.DeleteOutline, "Remove from Favorites", MaterialTheme.colorScheme.error) {
                    actionTarget = null
                    onRemoveFavorite(target)
                }
            }
        }
    }
}

@Composable
private fun FavoriteActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    LiquidGlassCard(cornerRadius = 26.dp, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.titleMedium, color = tint)
        }
    }
}

@Composable
private fun FavoriteGlassTile(
    contact: ContactEntity,
    isDark: Boolean,
    isReorderMode: Boolean,
    canMoveEarlier: Boolean,
    canMoveLater: Boolean,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onInfoClick: () -> Unit,
) {
    val isVideo = contact.favoriteChannel == FavoriteChannel.VIDEO.name
    val badgeColor = if (isVideo) {
        MaterialTheme.colorScheme.primary
    } else if (isDark) {
        IOSGreenDark
    } else {
        IOSGreenLight
    }

    LiquidGlassCard(
        cornerRadius = 30.dp,
        pressedScale = 0.94f,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("favorite_tile_${contact.id}"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ContactAvatar(
                    initials = contact.initials,
                    gradientIndex = contact.avatarGradientIndex,
                    photoUri = contact.photoUri,
                    size = 54.dp,
                    fontSize = 18.sp,
                )

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(badgeColor.copy(alpha = if (isDark) 0.18f else 0.12f))
                        .clickable(onClick = onInfoClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                        contentDescription = if (isVideo) "Video Call" else "Audio Call",
                        tint = badgeColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = contact.fullName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(3.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = IOSAmberWarm,
                    modifier = Modifier.size(12.dp),
                )
                val sdSuffix = contact.speedDialDigit?.let { " • #$it" }.orEmpty()
                Text(
                    text = "${if (isVideo) "Video" else contact.label}$sdSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isReorderMode) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        onClick = if (canMoveEarlier) onMoveEarlier else null,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Move Earlier",
                                tint = if (canMoveEarlier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            )
                        }
                    }
                    LiquidGlassCard(
                        cornerRadius = 20.dp,
                        onClick = if (canMoveLater) onMoveLater else null,
                        modifier = Modifier.size(36.dp),
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Move Later",
                                tint = if (canMoveLater) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FavoritePickerSheet(
    contacts: List<ContactEntity>,
    onPick: (ContactEntity, FavoriteChannel) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val candidates = remember(contacts) { contacts.filter { !it.isFavorite } }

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
        ) {
            Text(
                text = "Add to Favorites",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (candidates.isEmpty()) {
                Text(
                    text = "All contacts are already in your Favorites.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(340.dp),
                ) {
                    items(candidates, key = { it.id }) { contact ->
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            onClick = { onPick(contact, FavoriteChannel.CALL) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ContactAvatar(
                                    initials = contact.initials,
                                    gradientIndex = contact.avatarGradientIndex,
                                    photoUri = contact.photoUri,
                                    size = 42.dp,
                                    fontSize = 14.sp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = contact.phoneNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Filled.Star,
                                    contentDescription = "Pin favorite",
                                    tint = IOSAmberWarm,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
