package com.example.healtapp.data.network.api

import com.example.healtapp.data.network.dto.integrations.FatSecretLinkDto
import com.google.gson.JsonObject
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query
import retrofit2.http.Path
import retrofit2.http.Header
import com.example.healtapp.features.receptoria.*

interface IntegrationsApi {
    @GET("integrations/receptoria/status")
    suspend fun receptoriaStatus(): RecipeLinkStatus

    @POST("integrations/receptoria/link/start")
    suspend fun receptoriaStart(): RecipeLinkStart

    @POST("integrations/receptoria/link/revoke")
    suspend fun receptoriaRevoke(): RecipeLinkStatus

    @GET("integrations/receptoria/recipes")
    suspend fun receptoriaRecipes(@Query("limit") limit: Int, @Query("offset") offset: Int): RecipePage

    @GET("integrations/receptoria/recipes/{id}")
    suspend fun receptoriaRecipe(@Path("id") id: String): RecipeCard

    @POST("integrations/receptoria/recipes/{id}/preview")
    suspend fun receptoriaPreview(@Path("id") id: String, @Body body: RecipePortion): RecipePreview

    @POST("integrations/receptoria/recipes/{id}/import")
    suspend fun receptoriaImport(@Path("id") id: String, @Header("Idempotency-Key") key: String,
                                 @Body body: RecipeImport): com.example.healtapp.data.network.dto.meal.MealDto


    @POST("integrations/fatsecret/link")
    suspend fun linkFatSecret(@Body body: FatSecretLinkDto): Map<String, String>

    @DELETE("integrations/fatsecret/link")
    suspend fun unlinkFatSecret(): Map<String, String>

    @GET("integrations/fatsecret/foods/search")
    suspend fun searchFoods(@Query("q") query: String): JsonObject

    @GET("integrations/fatsecret/foods/barcode")
    suspend fun searchBarcode(@Query("barcode") barcode: String): JsonObject

    @GET("integrations/fatsecret/food")
    suspend fun getFood(@Query("food_id") foodId: String): JsonObject
}
