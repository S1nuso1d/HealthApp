package com.example.healtapp.features.mealplanning

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.features.receptoria.RecipeCard
import com.example.healtapp.features.receptoria.RecipeLinkStatus
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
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
import retrofit2.http.Query

data class PlanningIngredient(val name: String, val amount: Double?, val unit: String?)
data class PlanningStep(val text: String, @SerializedName("timer_seconds") val timerSeconds: Int?)
data class PlanningRecipe(
    @SerializedName("recipe_id") val id: String,
    val version: String,
    val title: String,
    val servings: Double?,
    val ingredients: List<PlanningIngredient>,
    val steps: List<PlanningStep>,
    @SerializedName("video_url") val videoUrl: String?,
    val source: String,
    @SerializedName("matches_preferences") val matchesPreferences: Boolean? = null,
    val description: String? = null,
    @SerializedName("meal_categories") val mealCategories: List<String>? = null,
    @SerializedName("image_key") val imageKey: String? = null,
)
data class PlannedMeal(val date: String, val slot: String, val recipe: PlanningRecipe)
data class GroceryLine(val name: String, val amount: Double?, val unit: String?, val complete: Boolean)
data class PlanningWeek(
    @SerializedName("week_start") val weekStart: String,
    val entries: List<PlannedMeal>,
    @SerializedName("grocery_list") val groceryList: List<GroceryLine>,
)
internal data class PlanningCatalog(val items: List<PlanningRecipe>)
internal data class PlanningEntryRequest(
    @SerializedName("week_start") val weekStart: String,
    val date: String,
    val slot: String,
    @SerializedName("recipe_id") val recipeId: String,
    val servings: Double,
    val source: String,
    val version: String,
)

data class LinkedPlanningSummary(
    @SerializedName("recipe_id") val id: String,
    val title: String,
    val servings: Double?,
)
internal data class LinkedPlanningPage(val items: List<LinkedPlanningSummary>, val total: Int)

internal interface MealPlanningApi {
    @GET("integrations/receptoria/status")
    suspend fun linkedStatus(): RecipeLinkStatus

    @GET("integrations/receptoria/recipes")
    suspend fun linkedCatalog(@Query("offset") offset: Int, @Query("limit") limit: Int = 20): LinkedPlanningPage

    @GET("integrations/receptoria/recipes/{id}")
    suspend fun linkedRecipe(@Path("id") id: String): RecipeCard

    @GET("meal-planning/recipes")
    suspend fun catalog(): PlanningCatalog

    @POST("meal-planning/recipes")
    suspend fun createPersonalRecipe(@Body request: PersonalRecipeRequest): PlanningRecipe

    @GET("meal-planning/week")
    suspend fun week(@Query("week_start") start: String): PlanningWeek

    @PUT("meal-planning/week/entries")
    suspend fun put(@Body entry: PlanningEntryRequest): PlanningWeek

    @DELETE("meal-planning/week/entries")
    suspend fun remove(
        @Query("week_start") start: String,
        @Query("date") date: String,
        @Query("slot") slot: String,
    ): PlanningWeek
}

data class PlanningState(
    val start: LocalDate = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
    val week: PlanningWeek? = null,
    val recipes: List<PlanningRecipe>? = null,
    val linked: Boolean? = null,
    val linkedItems: List<LinkedPlanningSummary> = emptyList(),
    val linkedTotal: Int = 0,
    val linkedOffset: Int = 0,
    val linkedSelection: PlanningRecipe? = null,
    val busy: Boolean = false,
    val creatingPersonalRecipe: Boolean = false,
    val personalRecipeError: String? = null,
    val error: String? = null,
)

@HiltViewModel
class MealPlanningViewModel @Inject constructor(retrofit: Retrofit) : ViewModel() {
    private val api = retrofit.create(MealPlanningApi::class.java)
    private val mutable = MutableStateFlow(PlanningState())
    val state = mutable.asStateFlow()

    fun reload() = operation {
        val start = mutable.value.start
        val week = api.week(start.toString())
        mutable.update { it.copy(week = week) }
        val catalog = api.catalog()
        mutable.update { it.copy(recipes = catalog.items) }
    }

    fun clearPersonalRecipeError() {
        if (!mutable.value.creatingPersonalRecipe) mutable.update { it.copy(personalRecipeError = null) }
    }

    fun createPersonalRecipe(request: PersonalRecipeRequest, onCreated: () -> Unit) {
        if (mutable.value.creatingPersonalRecipe) return
        mutable.update { it.copy(creatingPersonalRecipe = true, personalRecipeError = null) }
        viewModelScope.launch {
            val created = try {
                api.createPersonalRecipe(request)
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(creatingPersonalRecipe = false) }
                throw cancelled
            } catch (failure: Exception) {
                val message = when ((failure as? HttpException)?.code()) {
                    401 -> "Сессия истекла. Войдите снова."
                    409 -> "Не удалось создать рецепт. Проверьте раздел «Мои рецепты» перед повтором."
                    422 -> "Проверьте название, порции, ингредиенты и шаги."
                    else -> "Не удалось подтвердить создание. Проверьте «Мои рецепты» перед повтором."
                }
                mutable.update { it.copy(creatingPersonalRecipe = false, personalRecipeError = message) }
                return@launch
            }

            mutable.update { it.copy(recipes = (it.recipes.orEmpty() + created).distinctBy(PlanningRecipe::id)) }
            try {
                val catalog = api.catalog().items
                mutable.update { it.copy(recipes = (catalog + created).distinctBy(PlanningRecipe::id)) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Creation already succeeded. Keep the confirmed item and do not invite a second POST.
            } finally {
                mutable.update { it.copy(creatingPersonalRecipe = false) }
            }
            onCreated()
        }
    }

    fun loadLinked(more: Boolean = false) = operation {
        val existing = mutable.value
        if (!more && !api.linkedStatus().linked) {
            mutable.update { it.copy(linked = false, linkedItems = emptyList(), linkedOffset = 0, linkedTotal = 0) }
            return@operation
        }
        val offset = if (more) existing.linkedOffset else 0
        val page = api.linkedCatalog(offset)
        mutable.update {
            it.copy(
                linked = true,
                linkedItems = ((if (more) it.linkedItems else emptyList()) + page.items).distinctBy(LinkedPlanningSummary::id),
                linkedOffset = offset + page.items.size,
                linkedTotal = if (page.items.isEmpty()) offset else page.total,
            )
        }
    }

    fun openLinked(summary: LinkedPlanningSummary) = operation {
        val item = api.linkedRecipe(summary.id)
        mutable.update {
            it.copy(linkedSelection = PlanningRecipe(
                id = item.recipe_id,
                version = item.version,
                title = item.title,
                servings = item.servings,
                ingredients = item.ingredients.map { ingredient ->
                    PlanningIngredient(ingredient.name, ingredient.amount, ingredient.unit)
                },
                steps = item.steps.map { step -> PlanningStep(step, null) },
                videoUrl = item.video_url,
                source = "receptoria",
            ))
        }
    }

    fun consumeLinkedSelection() {
        mutable.update { it.copy(linkedSelection = null) }
    }

    fun changeWeek(days: Long) {
        if (mutable.value.busy) return
        val start = mutable.value.start.plusDays(days)
        mutable.update { it.copy(start = start, week = null) }
        reload()
    }

    fun save(date: LocalDate, slot: String, recipe: PlanningRecipe, servings: Double) = operation {
        val start = mutable.value.start
        if (!canScheduleMeal(date, LocalDate.now()) || date < start || date > start.plusDays(6)) return@operation
        val week = api.put(PlanningEntryRequest(start.toString(), date.toString(), slot, recipe.id, servings, recipe.source, recipe.version))
        mutable.update { it.copy(week = week) }
    }

    fun remove(entry: PlannedMeal) = operation {
        val week = api.remove(mutable.value.start.toString(), entry.date, entry.slot)
        mutable.update { it.copy(week = week) }
    }

    private fun operation(block: suspend () -> Unit) {
        if (mutable.value.busy) return
        mutable.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val message = when ((failure as? HttpException)?.code()) {
                    401 -> "Сессия истекла. Войдите снова."
                    404 -> "Рецепт или план недоступен."
                    409 -> "Данные изменились. Обновите план и повторите."
                    422 -> "Проверьте дату, приём пищи и количество порций."
                    else -> "Не удалось связаться с планом питания. Повторите попытку."
                }
                mutable.update { it.copy(error = message) }
            } finally {
                mutable.update { it.copy(busy = false) }
            }
        }
    }
}
