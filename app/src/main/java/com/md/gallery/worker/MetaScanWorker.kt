package com.md.gallery.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.md.gallery.data.db.MediaMeta
import com.md.gallery.data.db.MetaDao
import com.md.gallery.data.media.MediaRepository
import com.md.gallery.data.settings.SettingsRepository
import com.md.gallery.util.Bitmaps
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/** On-device analysis: dHash + GPS always; ML Kit labels / OCR / faces only if enabled in Settings. */
@HiltWorker
class MetaScanWorker @AssistedInject constructor(
    @Assisted private val ctx: Context,
    @Assisted params: WorkerParameters,
    private val meta: MetaDao,
    private val repo: MediaRepository,
    private val settings: SettingsRepository,
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val s = settings.settings.first()
        val wantMl = s.mlTagging || s.ocr || s.faces
        val known = meta.scannedIds().toHashSet()
        val all = repo.imageIdsNewestFirst()
        val allSet = all.toHashSet()
        val todo = LinkedHashSet<Long>()
        all.filterNot { it in known }.forEach { todo += it }
        if (wantMl) meta.mlPendingIds().filter { it in allSet }.forEach { todo += it }

        val labeler = if (s.mlTagging) ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.65f).build()) else null
        val recognizer = if (s.ocr) TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) else null
        val detector = if (s.faces) FaceDetection.getClient(
            FaceDetectorOptions.Builder().setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST).build()
        ) else null

        try {
            var i = 0
            val total = todo.size
            for (id in todo) {
                if (isStopped) break
                runCatching {
                    val existing = meta.get(id)
                    val uri = repo.imageUri(id)
                    val bmp = Bitmaps.decode(ctx, uri, 768)
                    if (bmp == null) {
                        meta.upsert((existing ?: MediaMeta(id)).copy(mlDone = true))
                    } else {
                        var m = existing ?: MediaMeta(id)
                        if (m.dhash == null) m = m.copy(dhash = Bitmaps.dHashOf(bmp))
                        if (m.lat == null) Bitmaps.gps(ctx, uri)?.let { (la, lo) -> m = m.copy(lat = la, lon = lo) }
                        if (wantMl && !m.mlDone) {
                            val img = InputImage.fromBitmap(bmp, 0)
                            var labels = labeler?.process(img)?.await()?.joinToString(" ") { it.text } ?: ""
                            val text = recognizer?.process(img)?.await()?.text ?: ""
                            val faces = detector?.process(img)?.await()?.size ?: 0
                            if (faces > 0) labels = "$labels face people".trim()
                            m = m.copy(labels = labels, ocr = text, faces = faces, mlDone = true)
                        }
                        meta.upsert(m)
                    }
                }
                i++
                if (i % 20 == 0) setProgress(workDataOf("done" to i, "total" to total))
            }
        } finally {
            labeler?.close(); recognizer?.close(); detector?.close()
        }
        return Result.success()
    }
}
