package com.example.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.DarkCanvasBase
import com.example.ui.theme.IOSBlueDark
import com.example.ui.theme.IOSTeal
import com.example.ui.theme.IOSVioletOrb
import com.example.ui.theme.LightCanvasBase
import com.example.ui.theme.LocalGlassIntensity
import com.example.ui.theme.LocalIsDarkTheme

@Composable
fun rememberIsReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) == 0f
        }.getOrDefault(false)
    }
}

@Composable
fun LiquidBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val intensity = LocalGlassIntensity.current
    val baseColor = if (isDark) DarkCanvasBase else LightCanvasBase

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Orb 1: Soft sapphire bloom top-left
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        IOSBlueDark.copy(alpha = ((if (isDark) 0.14f else 0.08f) * intensity).coerceIn(0f, 0.3f)),
                        Color.Transparent,
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.10f),
                    radius = size.width * 0.72f,
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width * 0.18f, size.height * 0.10f),
            )

            // Orb 2: Faint violet radial orb (0xFFBF5AF2, alpha 0.16 dark / 0.12 light) at top right
            val violetCenter = Offset(size.width * 0.78f, size.height * 0.16f)
            val violetRadius = size.width * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        IOSVioletOrb.copy(alpha = ((if (isDark) 0.16f else 0.12f) * intensity).coerceIn(0f, 0.3f)),
                        Color.Transparent,
                    ),
                    center = violetCenter,
                    radius = violetRadius,
                ),
                radius = violetRadius,
                center = violetCenter,
            )

            // Orb 3: Teal atmospheric depth orb lower-left
            val tealCenter = Offset(size.width * 0.15f, size.height * 0.85f)
            val tealRadius = size.width * 0.68f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        IOSTeal.copy(alpha = ((if (isDark) 0.09f else 0.07f) * intensity).coerceIn(0f, 0.25f)),
                        Color.Transparent,
                    ),
                    center = tealCenter,
                    radius = tealRadius,
                ),
                radius = tealRadius,
                center = tealCenter,
            )
        }
        content()
    }
}

@Composable
fun rememberJellyPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.92f,
    dampingRatio: Float = 0.45f,
): Float {
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberIsReducedMotion()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && !reducedMotion) pressedScale else 1f,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            spring(
                dampingRatio = dampingRatio,
                stiffness = 440f,
            )
        },
        label = "jelly_press_scale",
    )
    return scale
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 30.dp,
    topAlpha: Float = 1f,
    botAlpha: Float = 1f,
    shadowElevation: Dp = 16.dp,
    pressedScale: Float = 0.92f,
    brightenOnPress: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = LocalIsDarkTheme.current
    val intensity = LocalGlassIntensity.current
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reducedMotion = rememberIsReducedMotion()
    val isInteractive = onClick != null || onLongClick != null

    val scale = if (isInteractive) {
        rememberJellyPressScale(interactionSource, pressedScale = pressedScale, dampingRatio = 0.45f)
    } else {
        1f
    }

    val pressOverlayColor by animateColorAsState(
        targetValue = if (isInteractive && isPressed && brightenOnPress) {
            if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.55f)
        } else {
            Color.Transparent
        },
        animationSpec = if (reducedMotion) tween(0) else tween(90),
        label = "glass_press_brighten",
    )

    val baseBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF2C2C2E).copy(alpha = (topAlpha * 0.82f).coerceIn(0f, 1f)),
                Color(0xFF1C1C1E).copy(alpha = (botAlpha * 0.86f).coerceIn(0f, 1f)),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = (0.94f * topAlpha).coerceIn(0.65f, 1f)),
                Color(0xFFFAFAFF).copy(alpha = (0.92f * botAlpha).coerceIn(0.65f, 1f)),
            )
        )
    }

    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = ((if (isDark) 0.14f else 0.55f) * intensity).coerceIn(0.06f, 0.72f)),
            Color.White.copy(alpha = 0.02f),
            Color.Transparent,
        )
    )

    val borderBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.46f),
                Color.White.copy(alpha = 0.05f),
                Color.White.copy(alpha = 0.22f),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0x14000000),
                Color.White.copy(alpha = 0.9f),
            )
        )
    }

    val ambientShadow = Color.Black.copy(alpha = if (isDark) 0.45f else 0.10f)
    val spotShadow = Color.Black.copy(alpha = if (isDark) 0.55f else 0.16f)

    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(bounded = true),
            onClick = onClick,
        )
        else -> Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = ambientShadow,
                spotColor = spotShadow,
            )
            .clip(shape)
            .background(baseBrush)
            .background(sheenBrush)
            .background(pressOverlayColor)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(clickModifier),
        content = content,
    )
}

enum class ICallTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    FAVORITES(R.string.nav_favorites, Icons.Filled.Star, Icons.Outlined.StarOutline, "tab_favorites"),
    RECENTS(R.string.nav_recents, Icons.Filled.Schedule, Icons.Outlined.Schedule, "tab_recents"),
    CONTACTS(R.string.nav_contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts, "tab_contacts"),
    KEYPAD(R.string.nav_keypad, Icons.Filled.Dialpad, Icons.Outlined.Dialpad, "tab_keypad"),
}

@Composable
fun LiquidFloatingNavBar(
    selectedTab: ICallTab,
    missedCount: Int,
    onSelectTab: (ICallTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = rememberIsReducedMotion()
    val iconPack = com.example.ui.theme.LocalIconPack.current
    val density = rememberDensityMetrics()
    val tabs = ICallTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val pillShape = RoundedCornerShape(35.dp)

    val pillBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF2C2C2E).copy(alpha = 0.78f),
                Color(0xFF1C1C1E).copy(alpha = 0.90f),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFFF7F7FC).copy(alpha = 0.90f),
            )
        )
    }

    val sheenBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.14f else 0.55f),
            Color.White.copy(alpha = 0.02f),
            Color.Transparent,
        )
    )

    val borderBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.44f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.20f),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0x16000000),
                Color.White.copy(alpha = 0.92f),
            )
        )
    }

    val indicatorBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                Color.White.copy(alpha = 0.08f),
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.07f),
                Color.Black.copy(alpha = 0.04f),
            )
        )
    }

    val indicatorBorder = if (isDark) {
        Color.White.copy(alpha = 0.22f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
            .padding(bottom = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(density.navBarHeight)
                .shadow(
                    elevation = 24.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.65f else 0.18f),
                )
                .clip(pillShape)
                .background(pillBrush)
                .background(sheenBrush)
                .border(1.dp, borderBrush, pillShape)
                .padding(horizontal = 5.dp, vertical = 5.dp),
        ) {
            val itemWidth = maxWidth / tabs.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex,
                animationSpec = if (reducedMotion) {
                    tween(0)
                } else {
                    spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = 460f,
                    )
                },
                label = "nav_indicator_offset",
            )

            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(31.dp))
                    .background(indicatorBrush)
                    .border(0.75.dp, indicatorBorder, RoundedCornerShape(31.dp))
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = when {
                        isSelected && iconPack == com.example.data.local.IconPackOption.DUOTONE -> MaterialTheme.colorScheme.primary
                        isSelected && isDark -> Color.White
                        isSelected && !isDark -> MaterialTheme.colorScheme.primary
                        isDark -> Color.White.copy(alpha = 0.64f)
                        else -> Color(0xFF5A5A62)
                    }
                    val itemInteraction = remember { MutableInteractionSource() }
                    val itemScale = rememberJellyPressScale(itemInteraction, pressedScale = 0.90f)
                    val iconPopScale by animateFloatAsState(
                        targetValue = if (isSelected && !reducedMotion) 1.08f else 1f,
                        animationSpec = if (reducedMotion) {
                            tween(0)
                        } else {
                            spring(dampingRatio = 0.45f, stiffness = 420f)
                        },
                        label = "tab_icon_spring",
                    )
                    val label = stringResource(tab.labelRes)
                    val resolvedIcon = AppIconResolver.resolveTabIcon(tab, isSelected)

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clip(RoundedCornerShape(31.dp))
                            .clickable(
                                interactionSource = itemInteraction,
                                indication = null,
                                onClick = { onSelectTab(tab) },
                            )
                            .testTag(tab.testTag),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = iconPopScale
                                        scaleY = iconPopScale
                                    }
                                    .then(
                                        if (iconPack == com.example.data.local.IconPackOption.DUOTONE && isSelected) {
                                            Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        } else Modifier
                                    )
                            ) {
                                Icon(
                                    imageVector = resolvedIcon,
                                    contentDescription = label,
                                    tint = tint,
                                    modifier = Modifier.size(22.dp),
                                )
                                if (tab == ICallTab.RECENTS && missedCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 6.dp, y = (-3).dp)
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(MaterialTheme.colorScheme.error)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = label,
                                color = tint,
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionExplainerGlassCard(
    title: String,
    description: String,
    onGrantClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        cornerRadius = 30.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Security,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            LiquidGlassCard(
                cornerRadius = 30.dp,
                pressedScale = 0.92f,
                onClick = onGrantClick,
                modifier = Modifier.height(48.dp),
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.action_grant),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun GlassLoadingCard(
    label: String = "Loading…",
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        cornerRadius = 30.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.5.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun GlassErrorCard(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    LiquidGlassCard(
        cornerRadius = 30.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(30.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (onRetry != null) {
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    onClick = onRetry,
                    modifier = Modifier.height(48.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Retry",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}
