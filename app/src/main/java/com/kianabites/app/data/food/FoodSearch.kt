package com.kianabites.app.data.food

import com.kianabites.app.data.local.Micros
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/** A food from a database, with nutrition per 100 g. */
data class FoodResult(
    val id: String,
    val name: String,
    val brand: String?,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val microsPer100g: Micros? = null,
    /** Grams in one serving as the label states it, when known. */
    val servingGrams: Double?,
    val servingLabel: String?,
) {
    fun forGrams(grams: Double): Nutrition {
        val f = grams / 100.0
        return Nutrition(kcalPer100g * f, proteinPer100g * f, carbsPer100g * f, fatPer100g * f, microsPer100g?.scaled(f))
    }
}

data class Nutrition(
    val calories: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val micros: Micros? = null,
) {
    val summary: String
        get() = "${calories.roundToInt()} kcal · P ${proteinG.roundToInt()} · C ${carbsG.roundToInt()} · F ${fatG.roundToInt()}"
}

/**
 * Searches Open Food Facts (free, no key). The old cgi/search.pl now needs an account,
 * so this uses the search.openfoodfacts.org API.
 */
@Singleton
class FoodSearch @Inject constructor(private val http: HttpClient) {

    suspend fun search(query: String): List<FoodResult> {
        val response = http.get("https://search.openfoodfacts.org/search") {
            parameter("q", query)
            parameter("page_size", 25)
            parameter("fields", "code,product_name,brands,nutriments,serving_quantity,serving_size")
        }
        if (!response.status.isSuccess()) throw IOException("Food search returned ${response.status.value}")
        return parse(response.bodyAsText())
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun parse(body: String): List<FoodResult> {
            val hits = json.parseToJsonElement(body).jsonObject["hits"]?.jsonArray ?: return emptyList()
            return hits.mapNotNull { hit ->
                val o = hit as? JsonObject ?: return@mapNotNull null
                val name = o.string("product_name")?.trim().takeUnless { it.isNullOrBlank() } ?: return@mapNotNull null
                val n = o["nutriments"] as? JsonObject ?: return@mapNotNull null
                val kcal = n.number("energy-kcal_100g") ?: return@mapNotNull null
                FoodResult(
                    id = o.string("code") ?: name,
                    name = name,
                    brand = brand(o["brands"]),
                    kcalPer100g = kcal,
                    proteinPer100g = n.number("proteins_100g") ?: 0.0,
                    carbsPer100g = n.number("carbohydrates_100g") ?: 0.0,
                    fatPer100g = n.number("fat_100g") ?: 0.0,
                    microsPer100g = micros(n),
                    servingGrams = o.number("serving_quantity")?.takeIf { it > 0 },
                    servingLabel = o.string("serving_size"),
                )
            }
        }

        /** Open Food Facts gives minerals in grams per 100 g; the app keeps them in milligrams. */
        private fun micros(n: JsonObject): Micros? {
            fun mg(key: String) = n.number(key)?.times(1000)
            return Micros(
                fiberG = n.number("fiber_100g"),
                sugarG = n.number("sugars_100g"),
                sodiumMg = mg("sodium_100g"),
                potassiumMg = mg("potassium_100g"),
                calciumMg = mg("calcium_100g"),
                ironMg = mg("iron_100g"),
                vitaminCMg = mg("vitamin-c_100g"),
            ).takeUnless { it.isEmpty }
        }

        /** Brands come as a list like ["xx:stouffer-s"]; make the first one readable. */
        private fun brand(e: JsonElement?): String? {
            val raw = when (e) {
                is JsonArray -> (e.firstOrNull() as? JsonPrimitive)?.content
                is JsonPrimitive -> e.content.split(',').firstOrNull()
                else -> null
            } ?: return null
            return raw.substringAfter(':').replace('-', ' ').trim()
                .split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
                .takeIf { it.isNotBlank() }
        }

        private fun JsonObject.string(key: String) = (this[key] as? JsonPrimitive)?.content?.takeIf { it != "null" }
        private fun JsonObject.number(key: String) = (this[key] as? JsonPrimitive)?.let { it.doubleOrNull ?: it.content.toDoubleOrNull() }
    }
}
