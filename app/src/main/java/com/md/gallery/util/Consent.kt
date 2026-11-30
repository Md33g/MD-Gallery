package com.md.gallery.util

import android.app.Activity
import android.app.PendingIntent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.print.PrintHelper
import com.md.gallery.data.media.MediaItem

/** Launches a MediaStore consent dialog (trash / delete / write). Null = unsupported (needs Android 11+). */
@Composable
fun rememberConsentLauncher(onResult: (Boolean) -> Unit): (PendingIntent?) -> Unit {
    val ctx = LocalContext.current
    val cb = rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        cb.value(it.resultCode == Activity.RESULT_OK)
    }
    return remember {
        { pi: PendingIntent? ->
            if (pi == null) Toast.makeText(ctx, "This action needs Android 11 or newer", Toast.LENGTH_SHORT).show()
            else launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        }
    }
}

object ShareUtil {
    fun share(ctx: Context, items: List<MediaItem>) {
        if (items.isEmpty()) return
        val i = Intent(if (items.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = if (items.all { it.isVideo }) "video/*" else if (items.none { it.isVideo }) "image/*" else "*/*"
            if (items.size == 1) putExtra(Intent.EXTRA_STREAM, items[0].uri)
            else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList<Uri>(items.map { it.uri }))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, null))
    }

    fun copy(ctx: Context, item: MediaItem) {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newUri(ctx.contentResolver, item.name, item.uri))
        Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
    }

    fun wallpaper(ctx: Context, item: MediaItem) {
        val i = Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(item.uri, "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { ctx.startActivity(Intent.createChooser(i, "Set as wallpaper")) }
    }

    fun print(ctx: Context, item: MediaItem) {
        runCatching { PrintHelper(ctx).apply { scaleMode = PrintHelper.SCALE_MODE_FIT }.printBitmap(item.name, item.uri) }
    }

    fun openMap(ctx: Context, lat: Double, lon: Double) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon"))) }
    }
}
