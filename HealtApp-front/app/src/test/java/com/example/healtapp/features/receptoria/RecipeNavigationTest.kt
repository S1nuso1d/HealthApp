package com.example.healtapp.features.receptoria
import org.junit.Assert.*
import org.junit.Test

class RecipeNavigationTest {
    @Test fun onlyExactNavigationLinks() {
        assertEquals("abc_123", receptoriaRecipeFromUrl("https://health-app.ru/recipes/abc_123"))
        listOf("http://health-app.ru/recipes/1", "https://evil.example/recipes/1",
            "https://health-app.ru.evil.example/recipes/1", "https://fake@health-app.ru/recipes/1",
            "https://health-app.ru:8443/recipes/1", "https://health-app.ru/recipes/a%2Fb",
            "https://health-app.ru/recipes/1?token=secret", "https://health-app.ru/recipes/1#fragment",
            "https://health-app.ru/recipes/../1").forEach { assertNull(it, receptoriaRecipeFromUrl(it)) }
    }
    @Test fun portionsAreFinitePositiveAndLocaleFriendly() {
        assertEquals(1.5, parseRecipeServings("1,5")!!, 0.0)
        assertEquals(1.5, parseRecipeServings("1.5")!!, 0.0)
        assertEquals(20.0, parseRecipeServings("20")!!, 0.0)
        listOf("", "NaN", "Infinity", "0", "-1", "20.1").forEach { assertNull(parseRecipeServings(it)) }
    }
}
