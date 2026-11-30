package com.md.gallery.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.md.gallery.data.settings.HapticLevel
import com.md.gallery.ui.navigation.Tab
import com.md.gallery.ui.theme.MDGalleryTheme

/** Floating pill (or flat full-width) bottom bar. Everything is driven by parameters from DataStore. */
@Composable
fun MDGalleryBottomBar(
    tabs: List<Tab>,
    selected: Tab?,
    onSelect: (Tab) -> Unit,
    modifier: Modifier = Modifier,
    onDoubleTap: (Tab) -> Unit = {},
    floating: Boolean = true,
    showLabels: Boolean = true,
    haptics: Boolean = true,
    hapticLevel: HapticLevel = HapticLevel.MEDIUM,
    heightDp: Int = 64,
    cornerDp: Int = 32,
    translucent: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val view = LocalView.current
    val shape = if (floating) RoundedCornerShape(cornerDp.dp) else RectangleShape
    val glow = colors.primary.copy(alpha = 0.15f)
    fun buzz() {
        if (!haptics) return
        view.performHapticFeedback(
            when (hapticLevel) {
                HapticLevel.LIGHT -> HapticFeedbackConstants.CLOCK_TICK
                HapticLevel.MEDIUM -> HapticFeedbackConstants.VIRTUAL_KEY
                HapticLevel.HEAVY -> HapticFeedbackConstants.LONG_PRESS
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = if (floating) 24.dp else 0.dp)
            .padding(bottom = if (floating) 16.dp else 0.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
                .then(if (floating) Modifier.shadow(12.dp, shape, ambientColor = glow, spotColor = glow) else Modifier)
                .clip(shape)
                .background(colors.surfaceContainerHigh.copy(alpha = if (translucent) 0.92f else 1f), shape)
                .border(1.dp, colors.outline, shape)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                BarItem(
                    tab = tab,
                    selected = tab == selected,
                    showLabel = showLabels,
                    modifier = Modifier.weight(1f),
                    onClick = { buzz(); onSelect(tab) },
                    onDoubleClick = { buzz(); onDoubleTap(tab) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BarItem(
    tab: Tab,
    selected: Boolean,
    showLabel: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(vertical = 8.dp, horizontal = 2.dp)
            .clip(RoundedCornerShape(50))
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onDoubleClick = onDoubleClick)
            .semantics { role = Role.Tab; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(tab.icon, tab.label, tint = if (selected) colors.primary else colors.onSurfaceVariant)
            if (showLabel) {
                Text(tab.label, style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.primary else colors.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PreviewFloating() = MDGalleryTheme {
    MDGalleryBottomBar(Tab.entries.filter { it != Tab.Discover }, Tab.Photos, {}, floating = true)
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun PreviewStandardNoLabels() = MDGalleryTheme {
    MDGalleryBottomBar(Tab.entries.filter { it != Tab.Discover }, Tab.Search, {}, floating = false, showLabels = false, heightDp = 56)
}
