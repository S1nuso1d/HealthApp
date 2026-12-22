package com.example.healtapp.features.receptoria

data class RecipeLinkStatus(val enabled: Boolean, val linked: Boolean, val import_enabled: Boolean)
data class RecipeLinkStart(val telegram_url: String, val expires_at: String)
data class RecipeSummary(val recipe_id: String, val title: String, val servings: Int?, val time_minutes: Int?)
data class RecipePage(val items: List<RecipeSummary>, val total: Int, val limit: Int, val offset: Int)
data class RecipeIngredient(val name: String, val amount: Double?, val unit: String?)
data class RecipeNutrition(val calories: Double?, val protein_g: Double?, val fat_g: Double?,
                           val carbs_g: Double?, val source: String, val estimated: Boolean)
data class RecipeCard(val recipe_id: String, val version: String, val title: String, val servings: Double?,
                      val ingredients: List<RecipeIngredient>, val steps: List<String>,
                      val updated_at: String, val nutrition_per_serving: RecipeNutrition?, val video_url: String? = null)
data class RecipePortion(val version: String, val servings: Double)
data class RecipePreview(val recipe_id: String, val version: String, val title: String, val servings: Double,
                        val ingredients: List<RecipeIngredient>, val nutrition: RecipeNutrition?,
                        val import_enabled: Boolean)
data class RecipeImport(val version: String, val servings: Double, val meal_type: String,
                        val meal_time: String, val confirmed: Boolean = true)
