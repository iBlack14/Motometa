package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

/**
 * Handles compressing QR images for Firestore sync (< 160 KB Base64),
 * saving shareable QR files, copying account details, and launching
 * the Android system share sheet with both the QR image and formatted text.
 */
object PaymentQrHelper {
    private const val SHARED_DIR = "shared_qr"
    private const val MAX_QR_DIM = 1000
    private const val MAX_BASE64_LENGTH = 155_000

    suspend fun encodeQrFromUri(
        context: Context,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val rawBytes = appContext.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return@withContext Result.failure(IllegalStateException("No se pudo leer la imagen del QR."))

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_QR_DIM)
            val decoded = BitmapFactory.decodeByteArray(
                rawBytes, 0, rawBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return@withContext Result.failure(IllegalStateException("Formato de imagen no compatible."))

            // Draw onto pure white canvas so transparent QR PNGs always remain scannable
            val scaled = scaleDown(decoded, MAX_QR_DIM)
            val rgbBitmap = Bitmap.createBitmap(scaled.width, scaled.height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(rgbBitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            canvas.drawBitmap(scaled, 0f, 0f, null)

            // A QR is black and white: PNG keeps its edges perfectly sharp and is usually small.
            // Only when it does not fit, fall back to a high-quality JPEG (never below 75).
            fun encode(bmp: Bitmap, format: Bitmap.CompressFormat, quality: Int): String {
                val baos = ByteArrayOutputStream()
                bmp.compress(format, quality, baos)
                return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
            }
            var encoded = encode(rgbBitmap, Bitmap.CompressFormat.PNG, 100)
            var quality = 92
            while (encoded.length > MAX_BASE64_LENGTH && quality >= 75) {
                encoded = encode(rgbBitmap, Bitmap.CompressFormat.JPEG, quality)
                quality -= 6
            }
            // Last resort: a smaller (still scannable) image
            if (encoded.length > MAX_BASE64_LENGTH) {
                val smaller = scaleDown(rgbBitmap, 640)
                encoded = encode(smaller, Bitmap.CompressFormat.PNG, 100)
                if (encoded.length > MAX_BASE64_LENGTH) encoded = encode(smaller, Bitmap.CompressFormat.JPEG, 85)
                if (smaller !== rgbBitmap) smaller.recycle()
            }

            rgbBitmap.recycle()
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            if (encoded.length > MAX_BASE64_LENGTH) {
                Result.failure(IllegalStateException("La imagen es demasiado pesada. Intenta con una captura más ligera."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeQrBitmap(base64: String): Bitmap? = PhotoStorage.decodeBase64ToBitmap(base64)

    fun buildShareText(account: PaymentAccount): String = buildString {
        append(account.displayName())
        append(" (").append(account.money.spokenName()).append(")")
        if (account.holderName.isNotBlank()) {
            append("\nTitular: ").append(account.holderName.trim())
        }
        val number = displayAccountNumber(account)
        if (number.isNotBlank()) {
            append("\n").append(if (account.typeEnum.isPhoneWallet) "Celular" else "Cuenta").append(": ").append(number)
        }
        if (account.interbankCode.isNotBlank()) {
            append("\nCCI: ").append(account.interbankCode.trim())
        }
        if (account.notes.isNotBlank()) {
            append("\nNota: ").append(account.notes.trim())
        }
    }

    fun copyToClipboard(context: Context, label: String, value: String): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return false
            clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sharePaymentAccount(
        context: Context,
        account: PaymentAccount
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val text = buildShareText(account)
            val qrUri: Uri? = if (account.qrBase64.isNotBlank()) {
                val bitmap = decodeQrBitmap(account.qrBase64)
                if (bitmap != null) {
                    val dir = File(context.cacheDir, SHARED_DIR).apply { mkdirs() }
                    val safeId = account.id.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "qr" }
                    val file = File(dir, "motometa_qr_$safeId.png")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    bitmap.recycle()
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                } else null
            } else null

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                if (qrUri != null) {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, qrUri)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = ClipData.newRawUri("QR de pago", qrUri)
                } else {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }
            val chooser = Intent.createChooser(sendIntent, "Compartir ${account.displayName()}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) {
                context.startActivity(chooser)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
