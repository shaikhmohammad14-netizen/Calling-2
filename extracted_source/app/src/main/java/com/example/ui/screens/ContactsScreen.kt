package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.ContactNameOrder
import com.example.data.model.CallRecordEntity
import com.example.data.model.ContactEntity
import com.example.ui.components.ContactAvatar
import com.example.ui.components.GlassErrorCard
import com.example.ui.components.GlassLoadingCard
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.PermissionExplainerGlassCard
import com.example.ui.components.rememberDensityMetrics
import com.example.ui.components.rememberIsReducedMotion
import com.example.ui.components.rememberJellyPressScale
import com.example.ui.theme.IOSAmberWarm
import com.example.ui.theme.IOSBlueDark
import com.example.ui.theme.IOSBlueLight
import com.example.ui.theme.IOSGreenDark
import com.example.ui.theme.IOSGreenLight
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.launch

private val alphabetIndexChars = ('A'..'Z').toList() + '#'
private val contactGroups = listOf("All", "Personal", "Work", "VIP", "Family")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ContactsScreen(
    contacts: List<ContactEntity>,
    deletedCount: Int,
    myCard: ContactEntity?,
    searchQuery: String,
    selectedGroup: String,
    displayOrder: ContactNameOrder,
    isRefreshing: Boolean,
    errorMessage: String?,
    selectedDetailContact: ContactEntity?,
    selectedDetailCalls: List<CallRecordEntity>,
    onSearchQueryChange: (String) -> Unit,
    onGroupChange: (String) -> Unit,
    onContactClick: (ContactEntity) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onAddContactClick: () -> Unit,
    onSyncContactsClick: () -> Unit,
    onGrantContactsPermission: () -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavoriteDetail: (ContactEntity) -> Unit,
    onToggleBlockedDetail: (ContactEntity) -> Unit,
    onEditDetail: (ContactEntity) -> Unit,
    onDeleteDetail: (ContactEntity) -> Unit,
    onShareDetailVcf: (ContactEntity) -> Unit,
    contentBottomPadding: PaddingValues,
    modifier: Modifier = Modifier,
    todaysBirthdayIds: Set<Long> = emptySet(),
    onScanQrClick: () -> Unit = {},
    onOpenSmartSearch: () -> Unit = {},
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val density = rememberDensityMetrics()
    val reducedMotion = rememberIsReducedMotion()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val searchFocusRequester = remember { FocusRequester() }
    val hasReadContacts = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.READ_CONTACTS
    ) == PackageManager.PERMISSION_GRANTED

    val grouped = remember(contacts, displayOrder) {
        contacts.groupBy { c ->
            val keyName = c.displayName(displayOrder == ContactNameOrder.LAST_FIRST)
            val ch = keyName.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (ch in 'A'..'Z') ch else '#'
        }.toSortedMap(compareBy { if (it == '#') 'Z' + 1 else it })
    }

    val isTitleCollapsed by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 70
        }
    }
    val collapsedAlpha by animateFloatAsState(
        targetValue = if (isTitleCollapsed) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "contacts_collapsed_title_alpha",
    )

    val sectionIndexMap = remember(grouped, myCard, searchQuery, hasReadContacts, errorMessage, deletedCount) {
        val map = mutableMapOf<Char, Int>()
        var idx = 2 // 0 = Large Title, 1 = group pills
        if (!hasReadContacts) idx += 1
        if (errorMessage != null) idx += 1
        if (myCard != null && searchQuery.isBlank()) idx += 1
        grouped.keys.forEach { letter ->
            map[letter] = idx
            idx += 2 // stickyHeader + grouped card
        }
        map
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
    ) {
        val isWideTwoPane = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.TopCenter,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp),
                ) {
                    // Compact Top Bar with Centered Collapsed Title + Action Pills
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 6.dp, bottom = 4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.title_contacts),
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .graphicsLayer { alpha = collapsedAlpha },
                        )

                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                pressedScale = 0.92f,
                                onClick = onOpenSmartSearch,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("contacts_smart_search_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = "Smart Search",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                pressedScale = 0.92f,
                                onClick = onScanQrClick,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("contacts_scan_qr_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.QrCodeScanner,
                                        contentDescription = "Scan Contact QR Code",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                pressedScale = 0.92f,
                                onClick = onOpenDuplicates,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("contacts_duplicates_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Find Duplicates",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }

                            if (deletedCount > 0) {
                                LiquidGlassCard(
                                    cornerRadius = 30.dp,
                                    pressedScale = 0.92f,
                                    onClick = onOpenTrash,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("contacts_trash_button"),
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteSweep,
                                            contentDescription = "Recently Deleted",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                pressedScale = 0.92f,
                                onClick = onSyncContactsClick,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("contacts_sync_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Sync,
                                        contentDescription = stringResource(R.string.action_import_contacts),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }

                            LiquidGlassCard(
                                cornerRadius = 30.dp,
                                pressedScale = 0.92f,
                                onClick = onOpenSettings,
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("contacts_settings_button"),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = stringResource(R.string.action_settings),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Pinned Glass Search Capsule (36dp visual height inside 48dp accessible touch area)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 20.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { searchFocusRequester.requestFocus() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        LiquidGlassCard(
                            cornerRadius = 30.dp,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = stringResource(R.string.action_search),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.action_search),
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = onSearchQueryChange,
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            fontFamily = PlusJakartaFontFamily,
                                            fontWeight = FontWeight.Normal,
                                            fontSize = 15.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester)
                                            .testTag("contacts_search_input"),
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { onSearchQueryChange("") },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Scrollable List + Right-Edge A-Z Index Rail
                    Box(modifier = Modifier.weight(1f)) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 24.dp,
                                top = 4.dp,
                                bottom = contentBottomPadding.calculateBottomPadding() + 120.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item(key = "contacts_large_title") {
                                val largeAlpha by animateFloatAsState(
                                    targetValue = if (isTitleCollapsed) 0f else 1f,
                                    animationSpec = if (reducedMotion) tween(0) else tween(140),
                                    label = "contacts_large_title_alpha",
                                )
                                Text(
                                    text = stringResource(R.string.title_contacts),
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier
                                        .padding(top = 2.dp, bottom = 2.dp)
                                        .graphicsLayer { alpha = largeAlpha },
                                )
                            }

                            item(key = "contacts_groups") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(contactGroups) { grp ->
                                        val selected = grp == selectedGroup
                                        LiquidGlassCard(
                                            cornerRadius = 30.dp,
                                            shadowElevation = 6.dp,
                                            onClick = { onGroupChange(grp) },
                                            modifier = Modifier.height(36.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxHeight()
                                                    .background(
                                                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                        else Color.Transparent
                                                    )
                                                    .padding(horizontal = 14.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = grp,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!hasReadContacts) {
                                item(key = "contacts_perm_explainer") {
                                    PermissionExplainerGlassCard(
                                        title = stringResource(R.string.permission_contacts_title),
                                        description = stringResource(R.string.permission_contacts_desc),
                                        onGrantClick = onGrantContactsPermission,
                                    )
                                }
                            }

                            if (errorMessage != null) {
                                item(key = "contacts_error") {
                                    GlassErrorCard(
                                        message = errorMessage,
                                        onRetry = onSyncContactsClick,
                                    )
                                }
                            }

                            if (isRefreshing && grouped.isEmpty()) {
                                item(key = "contacts_loading") {
                                    GlassLoadingCard(label = "Syncing Contacts…")
                                }
                            }

                            // My Card Glass Row
                            if (myCard != null && searchQuery.isBlank() && selectedGroup == "All") {
                                item(key = "contacts_my_card") {
                                    LiquidGlassCard(
                                        cornerRadius = 30.dp,
                                        pressedScale = 0.96f,
                                        onClick = { onContactClick(myCard) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("contacts_my_card"),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 14.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            ContactAvatar(
                                                initials = myCard.initials,
                                                gradientIndex = myCard.avatarGradientIndex,
                                                photoUri = myCard.photoUri,
                                                size = 44.dp,
                                                fontSize = 15.sp,
                                            )
                                            Spacer(modifier = Modifier.width(14.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = myCard.fullName,
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 17.sp,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "My Card",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (grouped.isEmpty()) {
                                item(key = "contacts_empty") {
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
                                                imageVector = Icons.Filled.PersonSearch,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(44.dp),
                                            )
                                            Spacer(modifier = Modifier.height(14.dp))
                                            Text(
                                                text = stringResource(R.string.contacts_empty_title),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = stringResource(R.string.contacts_empty_subtitle),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                grouped.forEach { (letter, sectionContacts) ->
                                    stickyHeader(key = "header_$letter") {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                        ) {
                                            LiquidGlassCard(
                                                cornerRadius = 30.dp,
                                                shadowElevation = 6.dp,
                                            ) {
                                                Text(
                                                    text = letter.toString(),
                                                    fontFamily = PlusJakartaFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    item(key = "group_$letter") {
                                        LiquidGlassCard(
                                            cornerRadius = 30.dp,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                sectionContacts.forEachIndexed { index, contact ->
                                                    SwipeableContactRow(
                                                        contact = contact,
                                                        displayName = contact.displayName(displayOrder == ContactNameOrder.LAST_FIRST),
                                                        searchQuery = searchQuery,
                                                        isDark = isDark,
                                                        isBirthdayToday = todaysBirthdayIds.contains(contact.id),
                                                        rowVerticalPadding = density.rowVerticalPadding,
                                                        onClick = { onContactClick(contact) },
                                                        onCallSwipe = { onCallContact(contact) },
                                                        onMessageSwipe = {
                                                            val smsIntent = Intent(
                                                                Intent.ACTION_SENDTO,
                                                                Uri.parse("smsto:${contact.phoneNumber}"),
                                                            )
                                                            runCatching { context.startActivity(smsIntent) }
                                                        },
                                                    )
                                                    if (index < sectionContacts.lastIndex) {
                                                        HorizontalDivider(
                                                            modifier = Modifier.padding(start = 72.dp, end = 16.dp),
                                                            thickness = 0.5.dp,
                                                            color = if (isDark) {
                                                                Color.White.copy(alpha = 0.10f)
                                                            } else {
                                                                Color.Black.copy(alpha = 0.08f)
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (grouped.isNotEmpty()) {
                            AlphabetIndexRail(
                                availableLetters = grouped.keys,
                                onSelectLetter = { letter ->
                                    val target = sectionIndexMap[letter] ?: sectionIndexMap.entries
                                        .firstOrNull { it.key >= letter }?.value
                                    if (target != null) {
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(target)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 3.dp, bottom = contentBottomPadding.calculateBottomPadding()),
                            )
                        }
                    }
                }

                // Floating "+" Glass Button 16dp above nav bar
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    pressedScale = 0.90f,
                    shadowElevation = 20.dp,
                    onClick = onAddContactClick,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 20.dp,
                            bottom = contentBottomPadding.calculateBottomPadding() + 16.dp,
                        )
                        .size(60.dp)
                        .testTag("contacts_add_button"),
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.action_add_contact),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
            }

            // Tablet / Foldable Detail Pane
            if (isWideTwoPane && selectedDetailContact != null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    ContactDetailOverlay(
                        contact = selectedDetailContact,
                        callHistory = selectedDetailCalls,
                        onBack = {},
                        showBackButton = false,
                        onCallAudio = { onCallContact(it) },
                        onCallVideo = { onCallContact(it) },
                        onCarrierCall = { onCallContact(it) },
                        onToggleFavorite = onToggleFavoriteDetail,
                        onToggleBlocked = onToggleBlockedDetail,
                        onShareVCard = onShareDetailVcf,
                        onEditClick = onEditDetail,
                        onDeleteClick = onDeleteDetail,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableContactRow(
    contact: ContactEntity,
    displayName: String,
    searchQuery: String,
    isDark: Boolean,
    isBirthdayToday: Boolean,
    rowVerticalPadding: Dp,
    onClick: () -> Unit,
    onCallSwipe: () -> Unit,
    onMessageSwipe: () -> Unit,
) {
    val callColor = if (isDark) IOSGreenDark else IOSGreenLight
    val messageColor = if (isDark) IOSBlueDark else IOSBlueLight
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onCallSwipe()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onMessageSwipe()
                    false
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val direction = dismissState.dismissDirection
            val isSettled = direction == SwipeToDismissBoxValue.Settled
            val bgColor = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> callColor.copy(alpha = 0.88f)
                SwipeToDismissBoxValue.EndToStart -> messageColor.copy(alpha = 0.88f)
                SwipeToDismissBoxValue.Settled -> Color.Transparent
            }
            val align = when (direction) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                SwipeToDismissBoxValue.Settled -> Alignment.Center
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(horizontal = 22.dp),
                contentAlignment = align,
            ) {
                if (!isSettled && direction == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = stringResource(R.string.action_call),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_call),
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        )
                    }
                } else if (!isSettled && direction == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.action_message),
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color.White,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Message,
                            contentDescription = stringResource(R.string.action_message),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        },
        content = {
            val rowInteraction = remember { MutableInteractionSource() }
            val rowScale = rememberJellyPressScale(rowInteraction, pressedScale = 0.97f)
            val primaryColor = MaterialTheme.colorScheme.primary

            val annotatedName = remember(displayName, searchQuery, primaryColor) {
                val q = searchQuery.trim()
                val idx = if (q.isNotEmpty()) displayName.indexOf(q, ignoreCase = true) else -1
                buildAnnotatedString {
                    if (idx >= 0) {
                        append(displayName.substring(0, idx))
                        withStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold)) {
                            append(displayName.substring(idx, idx + q.length))
                        }
                        append(displayName.substring(idx + q.length))
                    } else {
                        append(displayName)
                    }
                }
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
                    .testTag("contact_row_${contact.id}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContactAvatar(
                    initials = contact.initials,
                    gradientIndex = contact.avatarGradientIndex,
                    photoUri = contact.photoUri,
                    size = 44.dp,
                    fontSize = 15.sp,
                )

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = annotatedName,
                            fontFamily = PlusJakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 17.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isBirthdayToday) {
                            Icon(
                                imageVector = Icons.Filled.Cake,
                                contentDescription = "Birthday or anniversary today",
                                tint = IOSAmberWarm,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        if (contact.isFavorite) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Favorite",
                                tint = IOSAmberWarm,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                        if (contact.isBlocked) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "Blocked",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(13.dp),
                            )
                        }
                    }
                    val subtitle = listOf(contact.company, contact.jobTitle)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun AlphabetIndexRail(
    availableLetters: Set<Char>,
    onSelectLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    var railHeightPx by remember { mutableIntStateOf(1) }
    var lastSelected by remember { mutableIntStateOf(-1) }
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier
            .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(availableLetters) {
                detectVerticalDragGestures { change, _ ->
                    change.consume()
                    val fraction = (change.position.y / railHeightPx.toFloat()).coerceIn(0f, 0.999f)
                    val index = (fraction * alphabetIndexChars.size).toInt()
                    if (index != lastSelected) {
                        lastSelected = index
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectLetter(alphabetIndexChars[index])
                    }
                }
            }
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        alphabetIndexChars.forEach { ch ->
            val hasItems = availableLetters.contains(ch)
            Text(
                text = ch.toString(),
                fontFamily = PlusJakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                color = if (hasItems) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.40f)
                },
                modifier = Modifier
                    .clickable(onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectLetter(ch)
                    })
                    .padding(horizontal = 4.dp),
            )
        }
    }
}
