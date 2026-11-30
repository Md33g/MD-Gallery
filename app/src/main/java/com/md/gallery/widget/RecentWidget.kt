package com.md.gallery.widget

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.os.Bundle
import android.provider.MediaStore
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.md.gallery.MainActivity
import com.md.gallery.ui.theme.Background
import com.md.gallery.ui.theme.OnSurface
import com.md.gallery.ui.theme.OnSurfaceVariant
import com.md.gallery.util.Bitmaps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Recent photos: 1 photo (small), 3 (medium), 6 (large). Tap opens the app; the arrow refreshes. */
class RecentWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Responsive(setOf(DpSize(110.dp, 110.dp), DpSize(250.dp, 110.dp), DpSize(250.dp, 250.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val bitmaps = withContext(Dispatchers.IO) { loadRecent(context, 6) }
        provideContent { Content(bitmaps) }
    }

    @Composable
    private fun Content(bitmaps: List<Bitmap>) {
        val size = LocalSize.current
        val n = when { size.height >= 200.dp -> 6; size.width >= 200.dp -> 3; else -> 1 }
        Box(
            GlanceModifier.fillMaxSize().background(ColorProvider(Background)).padding(3.dp).clickable(actionStartActivity<MainActivity>()),
        ) {
            if (bitmaps.isEmpty()) {
                Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Open MD Gallery", style = TextStyle(color = ColorProvider(OnSurfaceVariant)))
                }
            } else when (n) {
                1 -> Photo(bitmaps[0], GlanceModifier.fillMaxSize())
                3 -> Row(GlanceModifier.fillMaxSize()) { bitmaps.take(3).forEach { Photo(it, GlanceModifier.defaultWeight().fillMaxHeight().padding(1.dp)) } }
                else -> Column(GlanceModifier.fillMaxSize()) {
                    bitmaps.chunked(3).take(2).forEach { rowItems ->
                        Row(GlanceModifier.defaultWeight().fillMaxWidth()) {
                            rowItems.forEach { Photo(it, GlanceModifier.defaultWeight().fillMaxHeight().padding(1.dp)) }
                        }
                    }
                }
            }
            Box(GlanceModifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
                Text("↻", style = TextStyle(color = ColorProvider(OnSurface)),
                    modifier = GlanceModifier.padding(8.dp).clickable(actionRunCallback<RefreshAction>()))
            }
        }
    }

    @Composable
    private fun Photo(b: Bitmap, modifier: GlanceModifier) =
        Image(ImageProvider(b), "Recent photo", modifier = modifier, contentScale = ContentScale.Crop)

    private fun loadRecent(ctx: Context, n: Int): List<Bitmap> = runCatching {
        val args = Bundle().apply {
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf("date_added", "_id"))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            putInt(ContentResolver.QUERY_ARG_LIMIT, n)
        }
        val out = ArrayList<Bitmap>()
        ctx.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, arrayOf("_id"), args, null)?.use { c ->
            while (c.moveToNext()) {
                val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c.getLong(0))
                Bitmaps.thumb(ctx, uri, 256)?.let { out += it }
            }
        }
        out
    }.getOrDefault(emptyList())
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        RecentWidget().update(context, glanceId)
    }
}

class RecentWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RecentWidget()
}
