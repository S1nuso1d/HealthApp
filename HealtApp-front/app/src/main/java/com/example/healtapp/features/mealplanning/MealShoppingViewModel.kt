package com.example.healtapp.features.mealplanning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path

internal data class MealBasketLine(val id: Long, val name: String, val amount: Double?, val unit: String?, val source: String)
internal data class MealBasket(val items: List<MealBasketLine>)
internal data class MealBasketInput(val name: String, val amount: Double?, val unit: String?)
internal data class MealBasketFromPlan(
    val date: String,
    val slot: String,
    @SerializedName("ingredient_indexes") val indexes: List<Int>,
    @SerializedName("recipe_id") val recipeId: String,
    @SerializedName("recipe_version") val recipeVersion: String,
    val servings: Double?,
)

internal interface MealBasketApi {
    @GET("meal-planning/basket") suspend fun get(): MealBasket
    @POST("meal-planning/basket/from-plan") suspend fun fromPlan(@Body body: MealBasketFromPlan): MealBasket
    @POST("meal-planning/basket/items") suspend fun add(@Body body: MealBasketInput): MealBasket
    @PUT("meal-planning/basket/items/{id}") suspend fun update(@Path("id") id: Long, @Body body: MealBasketInput): MealBasket
    @DELETE("meal-planning/basket/items/{id}") suspend fun remove(@Path("id") id: Long): MealBasket
}

internal data class MealShoppingState(
    val basket: MealBasket? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val notice: String? = null,
)

@HiltViewModel
internal class MealShoppingViewModel @Inject constructor(retrofit: Retrofit) : ViewModel() {
    private val api = retrofit.create(MealBasketApi::class.java)
    private val mutable = MutableStateFlow(MealShoppingState())
    val state = mutable.asStateFlow()

    fun clearMessages() { mutable.update { it.copy(error = null, notice = null) } }
    fun reload() = operation { api.get() }

    fun addFromPlan(entry: PlannedMeal, selected: List<Int>, onDone: () -> Unit) {
        val indexes = validShoppingIndexes(selected, entry.recipe.ingredients.size)
        if (indexes.isEmpty()) return
        operation("Выбранные продукты в корзине", onDone) {
            api.fromPlan(MealBasketFromPlan(entry.date, entry.slot, indexes, entry.recipe.id, entry.recipe.version, entry.recipe.servings))
        }
    }

    fun save(id: Long?, input: MealBasketInput, onDone: () -> Unit) =
        operation(onDone = onDone) {
            if (id == null) api.add(input) else api.update(id, input)
        }

    fun remove(id: Long, onDone: () -> Unit) = operation(onDone = onDone) { api.remove(id) }

    private fun operation(
        notice: String? = null,
        onDone: () -> Unit = {},
        call: suspend () -> MealBasket,
    ) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, error = null, notice = null) }
        viewModelScope.launch {
            try {
                val result = call()
                mutable.update { it.copy(basket = result, notice = notice) }
                onDone()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val message = when ((failure as? HttpException)?.code()) {
                    401 -> "Сессия истекла. Войдите снова."
                    404 -> "Запись недоступна. Обновите список."
                    409 -> "Данные изменились. Обновите план или корзину."
                    422 -> "Проверьте выбранные продукты и количество."
                    else -> "Не удалось связаться с корзиной. Повторите попытку."
                }
                mutable.update { it.copy(error = message) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }
}
