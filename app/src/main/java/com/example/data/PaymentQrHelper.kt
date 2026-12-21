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
    private const val MAX_QR_DIM = 720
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

            var quality = 86
            var encoded: String
            do {
                val baos = ByteArrayOutputStream()
                rgbBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                quality -= 10
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 30)

            // Last-resort shrink if still over limit
            if (encoded.length > MAX_BASE64_LENGTH) {
                val smaller = scaleDown(rgbBitmap, 480)
                val baos = ByteArrayOutputStream()
                smaller.compress(Bitmap.CompressFormat.JPEG, 70, baos)
                encoded = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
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
        val currency = CurrencyOption.fromCode(account.currencyCode)
        append("💳 ").append(account.label.ifBlank { account.typeEnum.defaultLabel })
        append(" (").append(currency.shortLabelEs).append(")")
        if (account.holderName.isNotBlank()) {
            append("\nTitular: ").append(account.holderName.trim())
        }
        if (account.accountNumber.isNotBlank()) {
            val numberLabel = when (account.typeEnum) {
                PaymentAccountType.YAPE, PaymentAccountType.PLIN -> "Número"
                else -> "N° de cuenta"
            }
            append("\n").append(numberLabel).append(": ").append(account.accountNumber.trim())
        }
        if (account.interbankCode.isNotBlank()) {
            append("\nCCI / Interbancario: ").append(account.interbankCode.trim())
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
                    val file = File(dir, "motometa_qr_$safeId.jpg")
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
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
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, qrUri)
                    putExtra(Intent.EXTRA_TEXT, text)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = ClipData.newRawUri("QR de pago", qrUri)
                } else {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            }
            val chooser = Intent.createChooser(sendIntent, "Compartir ${account.label}").apply {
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
