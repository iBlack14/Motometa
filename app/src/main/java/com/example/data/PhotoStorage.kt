package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

data class ProcessedMotoPhoto(
    val localPath: String,
    val thumbnailBase64: String
)

object PhotoStorage {
    private const val DIR_NAME = "moto_photos"
    private const val MAX_LOCAL_DIM = 1440
    private const val MAX_THUMB_DIM = 480
    private const val MAX_BASE64_LENGTH = 155_000

    fun getLocalPhotoFile(context: Context, userId: String): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "moto_${userId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.jpg")
    }

    suspend fun savePickedPhoto(
        context: Context,
        userId: String,
        sourceUri: Uri
    ): Result<ProcessedMotoPhoto> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val rawBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("No se pudo leer la imagen seleccionada."))

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_LOCAL_DIM)

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return@withContext Result.failure(IllegalStateException("Formato de imagen no compatible."))

            val localBitmap = scaleDown(decoded, MAX_LOCAL_DIM)
            val localFile = getLocalPhotoFile(appContext, userId)
            FileOutputStream(localFile).use { out ->
                localBitmap.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }

            // Produce compact Base64 thumbnail so the bike photo syncs in Firestore safely (< 1MB doc)
            val thumbBitmap = scaleDown(localBitmap, MAX_THUMB_DIM)
            var quality = 72
            var encoded: String
            do {
                val baos = ByteArrayOutputStream()
                thumbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 24)

            if (thumbBitmap !== localBitmap) thumbBitmap.recycle()
            if (localBitmap !== decoded) localBitmap.recycle()
            decoded.recycle()

            val safeBase64 = if (encoded.length <= MAX_BASE64_LENGTH) encoded else ""
            Result.success(ProcessedMotoPhoto(localFile.absolutePath, safeBase64))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        if (largest > maxDim) {
            val halfLargest = largest / 2
            while (halfLargest / inSampleSize >= maxDim) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDown(bitmap: Bitmap, maxDim: Int): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / largest.toFloat()
        val newW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
