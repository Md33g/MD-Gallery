package com.md.gallery.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import androidx.exifinterface.media.ExifInterface
import kotlin.math.max

object Bitmaps {
    private fun orientation(ctx: Context, uri: Uri): Int = runCatching {
        ctx.contentResolver.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)

    /** Decodes an image so its longest side is >= maxSide (power-of-two sampling), EXIF-rotated. */
    fun decode(ctx: Context, uri: Uri, maxSide: Int): Bitmap? = runCatching {
        val r = ctx.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        val longest = max(bounds.outWidth, bounds.outHeight)
        while (longest / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = r.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        val rot = orientation(ctx, uri)
        if (rot == 0) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot.toFloat()) }, true)
    }.getOrNull()

    fun thumb(ctx: Context, uri: Uri, px: Int): Bitmap? =
        if (Build.VERSION.SDK_INT >= 29) runCatching { ctx.contentResolver.loadThumbnail(uri, Size(px, px), null) }.getOrNull()
        else decode(ctx, uri, px)

    fun videoDurationMs(ctx: Context, uri: Uri): Long = runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLong() ?: 0L
        } finally { r.release() }
    }.getOrDefault(0L)

    fun dHashOf(bitmap: Bitmap): Long {
        val s = Bitmap.createScaledBitmap(bitmap, 9, 8, true)
        val gray = IntArray(72) { i ->
            val p = s.getPixel(i % 9, i / 9)
            ((p shr 16 and 0xFF) * 299 + (p shr 8 and 0xFF) * 587 + (p and 0xFF) * 114) / 1000
        }
        if (s !== bitmap) s.recycle()
        return dHash(gray)
    }

    fun gps(ctx: Context, uri: Uri): Pair<Double, Double>? = runCatching {
        val u = if (Build.VERSION.SDK_INT >= 29) MediaStore.setRequireOriginal(uri) else uri
        ctx.contentResolver.openInputStream(u)?.use { ExifInterface(it).latLong }?.let { it[0] to it[1] }
    }.getOrNull()
}
