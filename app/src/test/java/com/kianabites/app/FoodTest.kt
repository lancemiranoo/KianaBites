package com.kianabites.app

import com.kianabites.app.data.food.FoodSearch
import com.kianabites.app.data.food.MealType
import com.kianabites.app.data.food.ScannedItem
import com.kianabites.app.ui.food.ReviewItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalTime

class FoodTest {
    @Test
    fun parsesOpenFoodFactsHits() {
        val body = """
            {"hits":[
              {"code":"1","brands":["xx:stouffer-s"],"serving_quantity":251.0,"serving_size":"1 serving (251 g)",
               "nutriments":{"energy-kcal_100g":139.0,"fat_100g":6.37,"carbohydrates_100g":12.75,"proteins_100g":7.57},
               "product_name":"FRIED CHICKEN"},
              {"code":"2","product_name":"No calories listed","nutriments":{}},
              {"code":"3","product_name":"Plain","nutriments":{"energy-kcal_100g":"50"}}
            ]}
        """.trimIndent()
        val foods = FoodSearch.parse(body)
        assertEquals(2, foods.size)
        assertEquals("Stouffer S", foods[0].brand)
        assertEquals(251.0, foods[0].servingGrams!!, 0.0)
        assertEquals(139.0 * 2, foods[0].forGrams(200.0).calories, 0.01)
        assertEquals(50.0, foods[1].kcalPer100g, 0.0)
        assertNull(foods[1].servingGrams)
    }

    @Test
    fun microsComeAcrossInMilligramsAndScale() {
        val body = """{"hits":[{"code":"9","product_name":"Banana","nutriments":{"energy-kcal_100g":89,"potassium_100g":0.358,"fiber_100g":2.6,"sodium_100g":0.001}}]}"""
        val banana = com.kianabites.app.data.food.FoodSearch.parse(body).single()
        val micros = banana.forGrams(120.0).micros!!
        assertEquals(429.6, micros.potassiumMg!!, 0.01)
        assertEquals(3.12, micros.fiberG!!, 0.01)
        assertEquals(1.2, micros.sodiumMg!!, 0.01)
        assertEquals(null, micros.calciumMg)
        val total = com.kianabites.app.data.local.Micros.sum(listOf(micros, null, com.kianabites.app.data.local.Micros(calciumMg = 10.0)))
        assertEquals(10.0, total.calciumMg!!, 0.001)
        assertEquals(429.6, total.potassiumMg!!, 0.01)
    }

    @Test
    fun mealTypeFollowsTheClock() {
        assertEquals(MealType.Breakfast, MealType.forTime(LocalTime.of(7, 30)))
        assertEquals(MealType.Lunch, MealType.forTime(LocalTime.of(12, 0)))
        assertEquals(MealType.Snack, MealType.forTime(LocalTime.of(16, 0)))
        assertEquals(MealType.Dinner, MealType.forTime(LocalTime.of(19, 0)))
        assertEquals(MealType.Snack, MealType.fromDb("unknown"))
    }

    @Test
    fun reviewItemScalesWithGrams() {
        val scanned = ScannedItem("Rice", "1 cup", 200.0, 260.0, 5.0, 56.0, 0.6)
        val half = ReviewItem(name = "Rice", grams = "100", original = scanned)
        assertEquals(130.0, half.calories, 0.01)
        assertEquals(28.0, half.carbsG, 0.01)
        assertFalse(ReviewItem(name = "Rice", grams = "", original = scanned).valid)
    }
}
