package com.md.gallery.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.md.gallery.data.media.MediaItem
import com.md.gallery.data.settings.DateStyle
import com.md.gallery.util.formatDate
import com.md.gallery.util.formatSize

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GridItem(
    item: MediaItem?,
    cornerDp: Int,
    showName: Boolean,
    showSize: Boolean,
    selected: Boolean,
    selecting: Boolean,
    ratio: Float?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(cornerDp.dp)
    Box(
        modifier = modifier
            .then(if (ratio != null) Modifier.aspectRatio(ratio) else Modifier)
            .clip(shape)
            .background(colors.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        if (item == null) return@Box
        AsyncImage(
            model = ImageRequest.Builder(context).data(item.uri).size(320).crossfade(true).build(),
            contentDescription = item.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (item.isVideo) {
            Icon(Icons.Filled.PlayCircle, "Video", tint = colors.onSurface,
                modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
        }
        if (showName || showSize) {
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(colors.background.copy(alpha = 0.6f)).padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                if (showName) Text(item.name, style = MaterialTheme.typography.labelMedium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (showSize) Text(formatSize(item.sizeBytes), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
            }
        }
        if (selecting) {
            if (selected) Box(Modifier.fillMaxSize().background(colors.primary.copy(alpha = 0.25f)))
            Icon(
                if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
                tint = if (selected) colors.primary else colors.onSurface,
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp).size(22.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ListRow(
    item: MediaItem?, selected: Boolean, selecting: Boolean, showSize: Boolean, dateStyle: DateStyle, cornerDp: Int,
    onClick: () -> Unit, onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(if (selected) colors.primaryContainer else colors.background)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(cornerDp.dp)).background(colors.surfaceContainerHigh)) {
            if (item != null) AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(item.uri).size(160).build(),
                contentDescription = item.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item?.name ?: "", style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (item != null) {
                Text(
                    formatDate(item.dateAddedMs, dateStyle) + if (showSize) " · " + formatSize(item.sizeBytes) else "",
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
                )
            }
        }
        if (selecting) Icon(if (selected) Icons.Filled.CheckCircle else Icons.Filled.RadioButtonUnchecked, null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant)
    }
}
