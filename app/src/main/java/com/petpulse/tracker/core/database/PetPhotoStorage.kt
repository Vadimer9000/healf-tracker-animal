package com.petpulse.tracker.core.database

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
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

    private val aiChatAttachmentsDir: File
        get() = File(context.filesDir, AI_CHAT_ATTACHMENTS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    private val aiChatAudioDir: File
        get() = File(context.filesDir, AI_CHAT_AUDIO_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    suspend fun savePetPhoto(sourceUri: Uri, petUuid: String): String? =
        savePetPhotoResult(sourceUri, petUuid).getOrNull()

    suspend fun savePetPhotoResult(sourceUri: Uri, petUuid: String): Result<String> =
        withContext(Dispatchers.IO) {
            val fileName = "${petUuid}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.jpg"
            saveCompressedImageResult(
                sourceUri = sourceUri,
                targetFile = File(photosDir, fileName),
                maxDimensionPx = MAX_DIMENSION_PX
            )
        }

    suspend fun saveAiChatImage(sourceUri: Uri, fileUuid: String = UUID.randomUUID().toString()): String? =
        withContext(Dispatchers.IO) {
            saveCompressedImage(
                sourceUri = sourceUri,
                targetFile = File(aiChatAttachmentsDir, "$fileUuid.jpg"),
                maxDimensionPx = AI_SCAN_MAX_DIMENSION_PX,
                jpegQuality = AI_SCAN_JPEG_QUALITY
            )
        }

    /**
     * High-resolution EXIF-safe image encoder for AI document/OCR scanning (2560px, JPEG Q92)
     * stored in cacheDir so cache cleanup clears temporary scan copies automatically.
     */
    suspend fun saveAiDocumentScanToCache(
        sourceUri: Uri,
        fileUuid: String = UUID.randomUUID().toString().take(8)
    ): String? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "ai_uploads").apply { if (!exists()) mkdirs() }
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(dir, "ai_img_$fileUuid.jpg"),
            maxDimensionPx = AI_SCAN_MAX_DIMENSION_PX,
            jpegQuality = AI_SCAN_JPEG_QUALITY
        )
    }

    suspend fun saveAiChatPdf(
        sourceUri: Uri,
        fileUuid: String = UUID.randomUUID().toString(),
        maxBytes: Long = MAX_DOCUMENT_BYTES
    ): String? =
        withContext(Dispatchers.IO) {
            copyUriToFile(sourceUri, File(aiChatAttachmentsDir, "$fileUuid.pdf"), maxBytes)
        }

    fun newAiChatAudioFile(fileUuid: String = UUID.randomUUID().toString()): File =
        File(aiChatAudioDir, "$fileUuid.m4a")

    suspend fun copyExistingFileToDir(sourcePath: String, targetFolder: String, targetName: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(sourcePath)
                if (!src.exists() || !src.isFile || src.length() <= 0L) return@runCatching null
                val dir = File(context.filesDir, targetFolder).apply { if (!exists()) mkdirs() }
                val dst = File(dir, targetName)
                src.copyTo(dst, overwrite = true)
                dst.absolutePath
            }.getOrNull()
        }

    suspend fun saveSymptomPhoto(sourceUri: Uri, logUuid: String, index: Int): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(symptomPhotosDir, "${logUuid}_${index}_${UUID.randomUUID().toString().take(6)}.jpg"),
            maxDimensionPx = SYMPTOM_MAX_DIMENSION_PX
        )
    }

    suspend fun saveVaccineStickerPhoto(sourceUri: Uri, recordUuid: String): String? = withContext(Dispatchers.IO) {
        saveCompressedImage(
            sourceUri = sourceUri,
            targetFile = File(vaccineStickersDir, "${recordUuid}_${System.currentTimeMillis()}.jpg"),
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

    suspend fun saveVisitPdf(
        sourceUri: Uri,
        fileUuid: String = UUID.randomUUID().toString(),
        maxBytes: Long = MAX_DOCUMENT_BYTES
    ): String? =
        withContext(Dispatchers.IO) {
            copyUriToFile(sourceUri, File(visitAttachmentsDir, "$fileUuid.pdf"), maxBytes)
        }

    private fun copyUriToFile(sourceUri: Uri, targetFile: File, maxBytes: Long = MAX_DOCUMENT_BYTES): String? =
        runCatching {
            val input = context.contentResolver.openInputStream(sourceUri) ?: return@runCatching null
            var totalRead = 0L
            var exceeded = false
            input.use { src ->
                FileOutputStream(targetFile).use { dst ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    while (true) {
                        val read = src.read(buffer)
                        if (read < 0) break
                        totalRead += read
                        if (totalRead > maxBytes) {
                            exceeded = true
                            break
                        }
                        dst.write(buffer, 0, read)
                    }
                    if (!exceeded) {
                        dst.flush()
                    }
                }
            }
            if (exceeded || targetFile.length() <= 0L) {
                targetFile.delete()
                null
            } else {
                targetFile.absolutePath
            }
        }.getOrNull()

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

    suspend fun clearAllMedia() = withContext(Dispatchers.IO) {
        listOf(
            photosDir,
            symptomPhotosDir,
            vaccineStickersDir,
            visitAttachmentsDir,
            aiChatAttachmentsDir,
            aiChatAudioDir
        ).forEach { dir ->
            runCatching { dir.deleteRecursively() }
        }
    }

    private fun saveCompressedImage(
        sourceUri: Uri,
        targetFile: File,
        maxDimensionPx: Int,
        jpegQuality: Int = JPEG_QUALITY
    ): String? = saveCompressedImageResult(sourceUri, targetFile, maxDimensionPx, jpegQuality).getOrNull()

    private fun saveCompressedImageResult(
        sourceUri: Uri,
        targetFile: File,
        maxDimensionPx: Int,
        jpegQuality: Int = JPEG_QUALITY
    ): Result<String> = runCatching {
        val decoded: Bitmap = decodeBitmapWithFallback(sourceUri, maxDimensionPx)
            ?: throw IllegalStateException("Не удалось декодировать изображение")

        val scaled = scaleDownIfNeeded(decoded, maxDimensionPx)
        if (scaled !== decoded) {
            decoded.recycle()
        }

        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        try {
            FileOutputStream(tmpFile).use { out ->
                val ok = scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                out.flush()
                if (!ok) {
                    throw IllegalStateException("Ошибка сжатия изображения в JPEG")
                }
            }
            if (tmpFile.length() <= 0L) {
                throw IllegalStateException("Сохраняемый файл изображения пуст")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            tmpFile.delete()
            throw e
        } finally {
            scaled.recycle()
        }

        targetFile.absolutePath
    }

    private fun decodeBitmapWithFallback(sourceUri: Uri, maxDimensionPx: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val viaImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                    val w = info.size.width
                    val h = info.size.height
                    val longest = max(w, h)
                    if (longest > maxDimensionPx && w > 0 && h > 0) {
                        val ratio = maxDimensionPx.toFloat() / longest.toFloat()
                        decoder.setTargetSize(
                            (w * ratio).toInt().coerceAtLeast(1),
                            (h * ratio).toInt().coerceAtLeast(1)
                        )
                    }
                }
            }.getOrNull()
            if (viaImageDecoder != null) {
                return if (viaImageDecoder.config == Bitmap.Config.HARDWARE) {
                    val soft = viaImageDecoder.copy(Bitmap.Config.ARGB_8888, false)
                    viaImageDecoder.recycle()
                    soft
                } else {
                    viaImageDecoder
                }
            }
        }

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
        return rotated
    }

    private fun deleteFileSafely(photoPath: String?, baseDir: File) {
        if (photoPath.isNullOrBlank()) return
        runCatching {
            val file = File(photoPath)
            val baseCanonical = baseDir.canonicalPath
            val fileCanonical = file.canonicalPath
            if (fileCanonical.startsWith(baseCanonical + File.separator) && file.exists()) {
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
        const val AI_CHAT_ATTACHMENTS_DIR_NAME = "ai_chat_attachments"
        const val AI_CHAT_AUDIO_DIR_NAME = "ai_chat_audio"
        private const val MAX_DIMENSION_PX = 1024
        private const val SYMPTOM_MAX_DIMENSION_PX = 1280
        private const val STICKER_MAX_DIMENSION_PX = 1600
        private const val VISIT_PHOTO_MAX_DIMENSION_PX = 2048
        private const val AI_SCAN_MAX_DIMENSION_PX = 2560
        private const val JPEG_QUALITY = 85
        private const val AI_SCAN_JPEG_QUALITY = 92
        const val MAX_DOCUMENT_BYTES = 10L * 1024L * 1024L
    }
}
