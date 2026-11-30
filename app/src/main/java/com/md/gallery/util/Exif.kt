package com.md.gallery.util

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface

data class ExifData(
    val make: String?, val model: String?, val iso: String?, val shutter: String?,
    val aperture: String?, val focal: String?, val width: Int, val height: Int,
    val dateTaken: String?, val lat: Double?, val lon: Double?,
)

object Exif {
    fun read(ctx: Context, uri: Uri): ExifData? = runCatching {
        val u = if (Build.VERSION.SDK_INT >= 29) runCatching { MediaStore.setRequireOriginal(uri) }.getOrDefault(uri) else uri
        val stream = runCatching { ctx.contentResolver.openInputStream(u) }.getOrNull() ?: ctx.contentResolver.openInputStream(uri)
        stream?.use { s ->
            val e = ExifInterface(s)
            val ll = e.latLong
            val exp = e.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, 0.0)
            ExifData(
                make = e.getAttribute(ExifInterface.TAG_MAKE),
                model = e.getAttribute(ExifInterface.TAG_MODEL),
                iso = e.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY),
                shutter = if (exp > 0) (if (exp < 1) "1/${(1 / exp).toInt()} s" else "$exp s") else null,
                aperture = e.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" },
                focal = e.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { f ->
                    f.split("/").let { p -> if (p.size == 2) "%.0f mm".format(p[0].toDouble() / p[1].toDouble()) else f }
                },
                width = e.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0),
                height = e.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0),
                dateTaken = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL),
                lat = ll?.get(0), lon = ll?.get(1),
            )
        }
    }.getOrNull()
}
