package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.IconPackOption
import com.example.data.local.UiDensityOption
import com.example.ui.theme.LocalIconPack
import com.example.ui.theme.LocalUiDensity

data class DensityMetrics(
    val rowVerticalPadding: Dp,
    val cardInnerPadding: Dp,
    val sectionSpacing: Dp,
    val navBarHeight: Dp,
)

@Composable
fun rememberDensityMetrics(): DensityMetrics {
    return when (LocalUiDensity.current) {
        UiDensityOption.COMPACT -> DensityMetrics(
            rowVerticalPadding = 8.dp,
            cardInnerPadding = 13.dp,
            sectionSpacing = 8.dp,
            navBarHeight = 62.dp,
        )
        UiDensityOption.COMFORTABLE -> DensityMetrics(
            rowVerticalPadding = 13.dp,
            cardInnerPadding = 18.dp,
            sectionSpacing = 12.dp,
            navBarHeight = 70.dp,
        )
    }
}

object AppIconResolver {
    @Composable
    fun resolveTabIcon(tab: ICallTab, selected: Boolean): ImageVector {
        val pack = LocalIconPack.current
        return when (pack) {
            IconPackOption.OUTLINE -> if (selected) tab.selectedIcon else tab.unselectedIcon
            IconPackOption.FILLED -> when (tab) {
                ICallTab.FAVORITES -> Icons.Filled.Star
                ICallTab.RECENTS -> Icons.Filled.Schedule
                ICallTab.CONTACTS -> Icons.Filled.Contacts
                ICallTab.KEYPAD -> Icons.Filled.Dialpad
            }
            IconPackOption.DUOTONE -> when (tab) {
                ICallTab.FAVORITES -> if (selected) Icons.Rounded.Star else Icons.Outlined.StarOutline
                ICallTab.RECENTS -> if (selected) Icons.Rounded.Schedule else Icons.Outlined.Schedule
                ICallTab.CONTACTS -> if (selected) Icons.Rounded.Contacts else Icons.Outlined.Contacts
                ICallTab.KEYPAD -> if (selected) Icons.Rounded.Dialpad else Icons.Outlined.Dialpad
            }
        }
    }
}
