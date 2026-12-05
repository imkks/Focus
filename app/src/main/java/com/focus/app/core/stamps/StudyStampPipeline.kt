package com.focus.app.core.stamps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import com.focus.app.core.config.FocusDefaults
import com.focus.app.core.database.dao.GrowthDao
import com.focus.app.core.database.entity.StudyStampEntity
import com.focus.app.core.streak.StudyGoalBackfillEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Local offline image pipeline for Study Stamps (EXIF orientation, 1080px + 256px WebP, 7 ColorMatrix filters).
 */
@Singleton
class StudyStampPipeline @Inject constructor(
    @ApplicationContext private val context: Context,
    private val growthDao: GrowthDao,
    private val backfillEngine: StudyGoalBackfillEngine,
) {

    fun fullImageFile(fileName: String): File {
        val dir = File(context.filesDir, "study_snaps").apply { mkdirs() }
        return File(dir, fileName)
    }

    fun thumbImageFile(fileName: String): File {
        val dir = File(context.filesDir, "study_snaps/thumbs").apply { mkdirs() }
        return File(dir, fileName)
    }

    suspend fun saveStampFromUri(
        uri: Uri,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
        sessionId: Long? = null,
        sessionStartMs: Long? = null,
    ): StudyStampEntity? = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it)
        } ?: return@withContext null

        val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val rotated = rotateIfNeeded(raw, orientation)
        if (rotated !== raw) raw.recycle()
        persistProcessedBitmap(rotated, caption, filter, shape, borderless, sessionId, sessionStartMs)
    }

    suspend fun saveStampFromBitmap(
        bitmap: Bitmap,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
        sessionId: Long? = null,
        sessionStartMs: Long? = null,
    ): StudyStampEntity = withContext(Dispatchers.IO) {
        persistProcessedBitmap(bitmap, caption, filter, shape, borderless, sessionId, sessionStartMs)
    }

    suspend fun deleteStamp(id: String) = withContext(Dispatchers.IO) {
        val existing = growthDao.getStampById(id) ?: return@withContext
        growthDao.softDeleteStamp(id, System.currentTimeMillis())
        fullImageFile(existing.fileName).delete()
        thumbImageFile(existing.fileName).delete()
    }

    private suspend fun persistProcessedBitmap(
        source: Bitmap,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
        sessionId: Long?,
        sessionStartMs: Long?,
    ): StudyStampEntity {
        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val fileName = "$id.webp"

        val scaledFull = scaleDownToMaxEdge(source, FocusDefaults.STUDY_STAMP_FULL_MAX_EDGE_PX)
        val filteredFull = applyColorFilter(scaledFull, filter)
        if (scaledFull !== source) scaledFull.recycle()

        val thumb = scaleDownToMaxEdge(filteredFull, FocusDefaults.STUDY_STAMP_THUMB_MAX_EDGE_PX)

        writeWebP(filteredFull, fullImageFile(fileName), FocusDefaults.STUDY_STAMP_FULL_WEBP_QUALITY)
        writeWebP(thumb, thumbImageFile(fileName), FocusDefaults.STUDY_STAMP_THUMB_WEBP_QUALITY)

        if (thumb !== filteredFull) thumb.recycle()
        if (filteredFull !== source) filteredFull.recycle()

        val entity = StudyStampEntity(
            id = id,
            epochDay = backfillEngine.epochDayFromMillis(now),
            sessionId = sessionId,
            sessionStartMs = sessionStartMs,
            createdAt = now,
            caption = StudyStampRules.sanitizeCaption(caption),
            filter = filter.key,
            shape = shape.formatValue(borderless),
            fileName = fileName,
            uploadStatus = "LOCAL_ONLY",
            updatedAt = now,
        )
        growthDao.upsertStamp(entity)
        return entity
    }

    private fun scaleDownToMaxEdge(src: Bitmap, maxEdge: Int): Bitmap {
        val longest = max(src.width, src.height)
        if (longest <= maxEdge) return src
        val ratio = maxEdge.toFloat() / longest.toFloat()
        val w = max(1, (src.width * ratio).roundToInt())
        val h = max(1, (src.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun applyColorFilter(src: Bitmap, filter: StudyStampFilter): Bitmap {
        if (filter == StudyStampFilter.ORIGINAL) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(filter.colorMatrix20))
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    suspend fun updateStampMeta(
        id: String,
        caption: String,
        filter: StudyStampFilter,
        shape: StudyStampShape,
        borderless: Boolean,
    ): StudyStampEntity? = withContext(Dispatchers.IO) {
        val existing = growthDao.getStampById(id) ?: return@withContext null
        val updated = existing.copy(
            caption = StudyStampRules.sanitizeCaption(caption),
            filter = filter.key,
            shape = shape.formatValue(borderless),
            updatedAt = System.currentTimeMillis(),
        )
        growthDao.upsertStamp(updated)
        updated
    }

    private fun rotateIfNeeded(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
                matrix.setRotate(180f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.setRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.setRotate(-90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(270f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    @Suppress("DEPRECATION")
    private fun writeWebP(bitmap: Bitmap, outFile: File, quality: Int) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(format, quality, fos)
        }
    }
}
