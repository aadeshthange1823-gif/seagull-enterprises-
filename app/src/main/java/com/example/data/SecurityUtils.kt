package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.min

object SecurityUtils {
    private const val PBKDF2_ITERATIONS = 10000
    private const val KEY_LENGTH_BITS = 256
    private const val MAX_BASE64_LENGTH = 290_000
    private val ALLOWED_MIME_TYPES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

    fun generateSalt(): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun hashSecret(secret: String, saltBase64: String): String {
        if (secret.isBlank()) return ""
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val hash = factory.generateSecret(spec).encoded
        return Base64.encodeToString(hash, Base64.NO_WRAP)
    }

    fun verifySecret(secret: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (secret.isBlank() || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return try {
            val actual = Base64.decode(hashSecret(secret, saltBase64), Base64.NO_WRAP)
            val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
            MessageDigest.isEqual(actual, expected)
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Validates MIME type, decodes safely with downsampling, compresses to JPEG <= 290k Base64 chars.
     */
    fun compressImageUriToBase64(context: Context, uri: Uri): Result<String> {
        return try {
            val mimeType = context.contentResolver.getType(uri)?.lowercase(Locale.ROOT)
            if (mimeType != null && mimeType !in ALLOWED_MIME_TYPES) {
                return Result.failure(IllegalArgumentException("Only JPG, PNG, or WEBP images are allowed."))
            }

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: return Result.failure(IllegalArgumentException("Unable to read selected image."))

            val rawW = boundsOptions.outWidth
            val rawH = boundsOptions.outHeight
            if (rawW <= 0 || rawH <= 0) {
                return Result.failure(IllegalArgumentException("Selected file is not a valid image."))
            }

            var sampleSize = 1
            while (rawW / sampleSize > 1000 || rawH / sampleSize > 1000) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return Result.failure(IllegalArgumentException("Failed to decode image."))

            val maxDim = 760f
            val scale = min(1f, min(maxDim / decoded.width, maxDim / decoded.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                decoded
            }

            var quality = 72
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 24)

            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()

            if (encoded.length > MAX_BASE64_LENGTH) {
                Result.failure(IllegalArgumentException("Image is too large even after compression. Please pick a smaller photo."))
            } else {
                Result.success(encoded)
            }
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

    fun isValidMobile(mobile: String): Boolean {
        val digits = mobile.filter { it.isDigit() }
        return digits.length in 7..15
    }

    fun csvCell(value: String): String {
        val sanitized = if (value.startsWith("=") || value.startsWith("+") || value.startsWith("-") || value.startsWith("@")) {
            "'$value"
        } else {
            value
        }
        return "\"${sanitized.replace("\"", "\"\"")}\""
    }
}

object DateFormatUtils {
    private val dateKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val monthKeyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
    private val displayDateFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
    private val timeLabelFmt = SimpleDateFormat("hh:mm a", Locale.US)
    private val hourFmt = SimpleDateFormat("HH", Locale.US)
    private val minuteFmt = SimpleDateFormat("mm", Locale.US)
    private val rupeeFmt = NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    fun todayKey(): String = dateKeyFmt.format(Date())
    fun currentMonthKey(): String = monthKeyFmt.format(Date())
    fun formatDateKey(millis: Long): String = dateKeyFmt.format(Date(millis))
    fun formatDisplayDate(millis: Long = System.currentTimeMillis()): String = displayDateFmt.format(Date(millis))
    fun formatTimeLabel(millis: Long = System.currentTimeMillis()): String = timeLabelFmt.format(Date(millis))

    fun isLateArrival(millis: Long): Boolean {
        val h = hourFmt.format(Date(millis)).toIntOrNull() ?: 0
        val m = minuteFmt.format(Date(millis)).toIntOrNull() ?: 0
        return h > 10 || (h == 10 && m > 15)
    }

    fun formatDuration(minutes: Long): String {
        if (minutes <= 0L) return "0h 0m"
        val h = minutes / 60
        val m = minutes % 60
        return "${h}h ${m}m"
    }

    fun formatInr(amount: Double): String = rupeeFmt.format(amount)
}
