package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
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

    // -----------------------------------------------------------------------
    // Goal photos (stored on the device, compressed JPEG, one file per goal)
    // -----------------------------------------------------------------------

    private const val GOAL_DIR_NAME = "goal_photos"
    private const val GOAL_DRAFT_DIR_NAME = "goal_photo_drafts"
    private const val CAMERA_DIR_NAME = "goal_camera"
    private const val MAX_GOAL_DIM = 1080
    private const val GOAL_JPEG_QUALITY = 82

    private fun safeName(raw: String) = raw.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    fun getGoalPhotoFile(context: Context, goalId: String): File {
        val dir = File(context.applicationContext.filesDir, GOAL_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "goal_${safeName(goalId)}.jpg")
    }

    /** The profile photo chosen in "Mi perfil" (kept on this phone, like goal photos). */
    fun getProfilePhotoFile(context: Context, userId: String): File = getGoalPhotoFile(context, "profile_$userId")

    suspend fun commitProfilePhoto(context: Context, userId: String, draft: File): Result<File> =
        commitGoalPhoto(context, "profile_$userId", draft)

    suspend fun deleteProfilePhoto(context: Context, userId: String) = deleteGoalPhoto(context, "profile_$userId")

    /** Empty file in the cache that the camera app can write into (shared through the FileProvider). */
    fun createCameraTargetFile(context: Context): File {
        val dir = File(context.applicationContext.cacheDir, CAMERA_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "camera_${System.currentTimeMillis()}.jpg")
    }

    /**
     * Decodes [sourceUri] (gallery or camera), fixes its EXIF rotation, scales it down and
     * compresses it to a draft JPEG used for the preview. Nothing is attached to a goal yet.
     */
    suspend fun createGoalPhotoDraft(context: Context, sourceUri: Uri): Result<File> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val rawBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("No se pudo leer la imagen."))
            if (rawBytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("La foto está vacía."))
            }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_GOAL_DIM)
            }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return@withContext Result.failure(IllegalStateException("Formato de imagen no compatible."))

            val rotation = runCatching {
                when (ExifInterface(rawBytes.inputStream()).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            }.getOrDefault(0f)
            val scaled = scaleDown(decoded, MAX_GOAL_DIM)
            val upright = if (rotation != 0f) {
                Bitmap.createBitmap(scaled, 0, 0, scaled.width, scaled.height, Matrix().apply { postRotate(rotation) }, true)
            } else scaled

            val dir = File(appContext.cacheDir, GOAL_DRAFT_DIR_NAME)
            if (!dir.exists()) dir.mkdirs()
            val draft = File(dir, "draft_${System.currentTimeMillis()}.jpg")
            FileOutputStream(draft).use { out ->
                upright.compress(Bitmap.CompressFormat.JPEG, GOAL_JPEG_QUALITY, out)
            }
            if (upright !== scaled) upright.recycle()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            Result.success(draft)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Moves a draft created by [createGoalPhotoDraft] to the goal's permanent photo file. */
    suspend fun commitGoalPhoto(context: Context, goalId: String, draft: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            val target = getGoalPhotoFile(context, goalId)
            draft.copyTo(target, overwrite = true)
            draft.delete()
            Result.success(target)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteGoalPhoto(context: Context, goalId: String) = withContext(Dispatchers.IO) {
        runCatching { getGoalPhotoFile(context, goalId).delete() }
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

/** What to do with a goal's photo when the goal form is saved. */
sealed interface GoalPhotoChange {
    data object Keep : GoalPhotoChange
    data object Remove : GoalPhotoChange
    data class Replace(val draft: File) : GoalPhotoChange
}
