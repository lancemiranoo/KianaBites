package com.kianabites.app.data.food

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.storage.storage
import io.github.jan.supabase.exceptions.RestException
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.kianabites.app.data.local.Micros
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/** One food Kiana spotted in a photo. Nutrition is for the whole portion shown. */
@Serializable
data class ScannedItem(
    val name: String,
    val portion: String,
    val grams: Double,
    val calories: Double,
    @SerialName("protein_g") val proteinG: Double,
    @SerialName("carbs_g") val carbsG: Double,
    @SerialName("fat_g") val fatG: Double,
    @SerialName("fiber_g") val fiberG: Double? = null,
    @SerialName("sugar_g") val sugarG: Double? = null,
    @SerialName("sodium_mg") val sodiumMg: Double? = null,
    @SerialName("potassium_mg") val potassiumMg: Double? = null,
    @SerialName("calcium_mg") val calciumMg: Double? = null,
    @SerialName("iron_mg") val ironMg: Double? = null,
    @SerialName("vitamin_c_mg") val vitaminCMg: Double? = null,
) {
    val micros: Micros get() = Micros(fiberG, sugarG, sodiumMg, potassiumMg, calciumMg, ironMg, vitaminCMg)
}

@Serializable
data class MealScan(
    val items: List<ScannedItem>,
    val note: String? = null,
    /** AI requests left today, as the server counts them. */
    val remaining: Int? = null,
    /** Storage path of the uploaded photo, so logged entries can point at it. */
    @SerialName("photo_path") val photoPath: String? = null,
)

/** The photo didn't reach Storage, so the AI was never asked. The cause says why. */
class PhotoUploadException(cause: Throwable) : Exception("photo upload failed", cause)

/** Thrown when today's 20 AI requests are used up. */
class DailyLimitException : Exception("daily_limit")

/**
 * The scan function answered with an error. [code] is its error code (for example `not_configured`
 * or `ai_failed`), or Supabase's own code such as `NOT_FOUND` when the function isn't deployed.
 */
class ScanFailedException(val code: String, val status: Int) : Exception("scan failed: $status $code")

/**
 * Meal photo scan: shrink the photo, upload it to the private `meal-photos` bucket under the
 * user's folder, then ask the `meal-photo` Edge Function (which calls Gemini Flash) what's in it.
 * No AI key lives in the app; the function holds it as a Supabase secret.
 */
@Singleton
class MealScanRepository @Inject constructor(private val supabase: SupabaseClient) {

    suspend fun scan(photo: File): MealScan {
        val userId = supabase.auth.currentUserOrNull()?.id ?: error("Not authenticated")
        val bytes = withContext(Dispatchers.Default) { shrink(photo) }
        val path = "$userId/${UUID.randomUUID()}.jpg"
        try {
            supabase.storage.from(BUCKET).upload(path, bytes) { upsert = false }
        } catch (e: Exception) {
            throw PhotoUploadException(e)
        }

        val response = try {
            supabase.functions.invoke(function = FUNCTION, body = ScanRequest(path))
        } catch (e: RestException) {
            // supabase-kt throws for most non-2xx answers; the message holds the body.
            throw failure(e.statusCode, e.message.orEmpty())
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw failure(response.status.value, body)
        val result = json.decodeFromString<MealScan>(body)
        return result.copy(photoPath = path)
    }

    @Serializable
    private data class ScanRequest(val path: String)

    private fun failure(status: Int, text: String): Exception {
        val code = CODES.firstOrNull { it in text } ?: if (status == 404) "NOT_FOUND" else "http_$status"
        return if (code == "daily_limit") DailyLimitException() else ScanFailedException(code, status)
    }

    companion object {
        const val BUCKET = "meal-photos"
        const val FUNCTION = "meal-photo"
        private val CODES = listOf(
            "daily_limit", "not_configured", "ai_busy", "ai_failed", "ai_bad_output", "photo_not_found",
            "not_authenticated", "forbidden_path", "usage_lookup_failed", "NOT_FOUND",
        )
        private const val MAX_SIDE = 1024
        private val json = Json { ignoreUnknownKeys = true }

        /** Downscales to at most 1024 px on the long side, fixes rotation, and re-encodes as JPEG. */
        fun shrink(file: File): ByteArray {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val decoded = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?: error("Couldn't read the photo")
            val scale = MAX_SIDE.toFloat() / max(decoded.width, decoded.height)
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                postRotate(rotationOf(file))
            }
            val bitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            return ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
                out.toByteArray()
            }
        }

        private fun rotationOf(file: File): Float = when (
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
    }
}
