package com.petpulse.tracker.core.database

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class PetPhotoStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val photosDir: File
        get() = File(context.filesDir, PHOTOS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val symptomPhotosDir: File
        get() = File(context.filesDir, SYMPTOM_PHOTOS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val vaccineStickersDir: File
        get() = File(context.filesDir, VACCINE_STICKERS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val visitAttachmentsDir: File
        get() = File(context.filesDir, VISIT_ATTACHMENTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    suspend fun savePetPhoto(sourceUri: Uri, petUuid: String): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(photosDir, "$petUuid.jpg"),
            maxDimensionPx = MAX_DIMENSION_PX
        )
    }

    suspend fun saveSymptomPhoto(sourceUri: Uri, logUuid: String, index: Int): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(symptomPhotosDir, "${logUuid}_$index.jpg"),
            maxDimensionPx = SYMPTOM_MAX_DIMENSION_PX
        )
    }

    suspend fun saveVaccineStickerPhoto(sourceUri: Uri, recordUuid: String): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(vaccineStickersDir, "$recordUuid.jpg"),
            maxDimensionPx = STICKER_MAX_DIMENSION_PX
        )
    }

    suspend fun saveVisitPhoto(sourceUri: Uri, visitUuid: String, index: Int): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(visitAttachmentsDir, "${visitUuid}_${index}_${UUID.randomUUID().toString().take(8)}.jpg"),
            maxDimensionPx = VISIT_PHOTO_MAX_DIMENSION_PX
        )
    }

    suspend fun saveVisitPdf(sourceUri: Uri, fileUuid: String = UUID.randomUUID().toString()): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetFile = File(visitAttachmentsDir, "$fileUuid.pdf")
                val input = context.contentResolver.openInputStream(sourceUri) ?: return@runCatching null
                input.use { src ->
                    FileOutputStream(targetFile).use { dst ->
                        src.copyTo(dst)
                        dst.flush()
                    }
                }
                if (targetFile.length() <= 0L) {
                    targetFile.delete()
                    null
                } else {
                    targetFile.absolutePath
                }
            }.getOrNull()
        }

    suspend fun deleteVisitAttachment(path: String?) = withContext(Dispatchers.IO) {
        deleteFileSafely(path, visitAttachmentsDir)
    }

    suspend fun deletePetPhoto(photoPath: String?) = withContext(Dispatchers.IO) {
        deleteFileSafely(photoPath, photosDir)
    }

    suspend fun deleteSymptomPhoto(photoPath: String?) = withContext(Dispatchers.IO) {
        deleteFileSafely(photoPath, symptomPhotosDir)
    }

    suspend fun deleteVaccineStickerPhoto(photoPath: String?) = withContext(Dispatchers.IO) {
        deleteFileSafely(photoPath, vaccineStickersDir)
    }

    private fun saveCompressedImage(
        sourceUri: Uri,
        targetFile: File,
        maxDimensionPx: Int
    ): String? = runCatching {
        val orientation = readExifOrientation(sourceUri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimensionPx)
        }

        val rawBitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val rotated = applyExifOrientation(rawBitmap, orientation)
        if (rotated !== rawBitmap) {
            rawBitmap.recycle()
        }

        val scaled = scaleDownIfNeeded(rotated, maxDimensionPx)
        if (scaled !== rotated) {
            rotated.recycle()
        }

        try {
            FileOutputStream(targetFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.flush()
            }
        } finally {
            scaled.recycle()
        }

        targetFile.absolutePath
    }.getOrNull()

    private fun deleteFileSafely(photoPath: String?, baseDir: File) {
        if (photoPath.isNullOrBlank()) return
        runCatching {
            val file = File(photoPath)
            val baseCanonical = baseDir.canonicalPath
            val fileCanonical = file.canonicalPath
            if (fileCanonical.startsWith(baseCanonical) && file.exists()) {
                file.delete()
            }
        }
    }

    private fun readExifOrientation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
    }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longestSide = max(bitmap.width, bitmap.height)
        if (longestSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longestSide.toFloat()
        val newWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newWidth, newHeight, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sampleSize = 1
        val longest = max(width, height)
        while (longest / (sampleSize * 2) >= maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    companion object {
        private const val PHOTOS_DIR_NAME = "pet_photos"
        private const val SYMPTOM_PHOTOS_DIR_NAME = "symptom_photos"
        private const val VACCINE_STICKERS_DIR_NAME = "vaccine_stickers"
        private const val VISIT_ATTACHMENTS_DIR_NAME = "visit_attachments"
        private const val MAX_DIMENSION_PX = 1024
        private const val SYMPTOM_MAX_DIMENSION_PX = 1280
        private const val STICKER_MAX_DIMENSION_PX = 1280
        private const val VISIT_PHOTO_MAX_DIMENSION_PX = 1600
        private const val JPEG_QUALITY = 85
    }
}
