package com.example.healtapp.features.mealplanning

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.features.receptoria.RecipeCard
import com.example.healtapp.features.receptoria.RecipeLinkStatus
import com.google.gson.annotations.SerializedName
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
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
    @SerializedName("photo_revision") val photoRevision: String? = null,
)
data class PlannedMeal(val date: String, val slot: String, val recipe: PlanningRecipe)
data class GroceryLine(val name: String, val amount: Double?, val unit: String?, val complete: Boolean)
data class PlanningWeek(
    @SerializedName("week_start") val weekStart: String,
    val entries: List<PlannedMeal>,
    @SerializedName("grocery_list") val groceryList: List<GroceryLine>,
)
internal data class ParsePersonalRecipeRequest(val text: String)

data class ParsedPersonalRecipe(
    val title: String?,
    val description: String?,
    val servings: Double?,
    @SerializedName("meal_categories") val mealCategories: List<String>,
    val ingredients: List<PlanningIngredient>,
    val steps: List<PlanningStep>,
    val warnings: List<String>,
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

    @POST("meal-planning/recipes/parse")
    suspend fun parsePersonalRecipe(@Body request: ParsePersonalRecipeRequest): ParsedPersonalRecipe

    @Multipart
    @POST("meal-planning/recipes/{recipe_id}/photo")
    suspend fun uploadPersonalRecipePhoto(
        @Path("recipe_id") recipeId: String,
        @Part file: MultipartBody.Part,
    ): PlanningRecipe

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
    val personalRecipeDraft: ParsedPersonalRecipe? = null,
    val parsingPersonalRecipe: Boolean = false,
    val personalRecipeParseError: String? = null,
    val personalRecipeAwaitingPhoto: PlanningRecipe? = null,
    val error: String? = null,
)

@HiltViewModel
class MealPlanningViewModel @Inject constructor(
    retrofit: Retrofit,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    private var parseJob: Job? = null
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
        if (mutable.value.creatingPersonalRecipe) return
        parseJob?.cancel()
        mutable.update { it.copy(
            personalRecipeError = null,
            personalRecipeDraft = null,
            parsingPersonalRecipe = false,
            personalRecipeParseError = null,
            personalRecipeAwaitingPhoto = null,
        ) }
    }

    fun parsePersonalRecipe(text: String) {
        if (text.isBlank() || text.length > 6_000 || mutable.value.parsingPersonalRecipe) return
        mutable.update { it.copy(parsingPersonalRecipe = true, personalRecipeParseError = null) }
        parseJob = viewModelScope.launch {
            try {
                val draft = api.parsePersonalRecipe(ParsePersonalRecipeRequest(text))
                mutable.update { it.copy(personalRecipeDraft = draft, parsingPersonalRecipe = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                val message = when ((failure as? HttpException)?.code()) {
                    503 -> "ИИ-разбор сейчас недоступен. Можно заполнить рецепт вручную."
                    422 -> "Проверьте текст рецепта и повторите попытку."
                    else -> "Не удалось разобрать рецепт. Текст остался здесь; можно продолжить вручную."
                }
                mutable.update { it.copy(parsingPersonalRecipe = false, personalRecipeParseError = message) }
            }
        }
    }

    fun createPersonalRecipe(request: PersonalRecipeRequest, photo: Uri?, onCreated: () -> Unit) {
        if (mutable.value.creatingPersonalRecipe || mutable.value.personalRecipeAwaitingPhoto != null) return
        mutable.update { it.copy(creatingPersonalRecipe = true, personalRecipeError = null) }
        viewModelScope.launch {
            val photoPart = try {
                photo?.let { preparePhoto(it) }
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(creatingPersonalRecipe = false) }
                throw cancelled
            } catch (_: Exception) {
                mutable.update { it.copy(
                    creatingPersonalRecipe = false,
                    personalRecipeError = "Не удалось открыть фото. Выберите JPEG, PNG или WebP до 5 МБ либо уберите фото.",
                ) }
                return@launch
            }
            val created = try {
                api.createPersonalRecipe(request)
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(creatingPersonalRecipe = false) }
                throw cancelled
            } catch (failure: Exception) {
                val message = when ((failure as? HttpException)?.code()) {
                    401 -> "Сессия истекла. Войдите снова."
                    422 -> "Проверьте название, порции, ингредиенты и шаги."
                    else -> "Не удалось подтвердить создание. Проверьте «Мои рецепты» перед повтором."
                }
                mutable.update { it.copy(creatingPersonalRecipe = false, personalRecipeError = message) }
                return@launch
            }
            rememberConfirmedRecipe(created)
            if (photoPart != null) {
                mutable.update { it.copy(personalRecipeAwaitingPhoto = created) }
                uploadRecipePhoto(created, photoPart, onCreated)
            } else {
                finishCreatedRecipe(created, onCreated)
            }
        }
    }

    fun retryPersonalRecipePhoto(photo: Uri, onCreated: () -> Unit) {
        val recipe = mutable.value.personalRecipeAwaitingPhoto ?: return
        if (mutable.value.creatingPersonalRecipe) return
        mutable.update { it.copy(creatingPersonalRecipe = true, personalRecipeError = null) }
        viewModelScope.launch {
            val part = try {
                preparePhoto(photo)
            } catch (cancelled: CancellationException) {
                mutable.update { it.copy(creatingPersonalRecipe = false) }
                throw cancelled
            } catch (_: Exception) {
                mutable.update { it.copy(
                    creatingPersonalRecipe = false,
                    personalRecipeError = "Рецепт сохранён. Выберите JPEG, PNG или WebP до 5 МБ.",
                ) }
                return@launch
            }
            uploadRecipePhoto(recipe, part, onCreated)
        }
    }

    private suspend fun preparePhoto(uri: Uri): MultipartBody.Part = withContext(Dispatchers.IO) {
        val body = personalRecipePhotoBytes(context, uri).toRequestBody("image/jpeg".toMediaType())
        MultipartBody.Part.createFormData("file", "recipe.jpg", body)
    }

    private suspend fun uploadRecipePhoto(recipe: PlanningRecipe, part: MultipartBody.Part, onCreated: () -> Unit) {
        val updated = try {
            api.uploadPersonalRecipePhoto(recipe.id, part)
        } catch (cancelled: CancellationException) {
            mutable.update { it.copy(creatingPersonalRecipe = false) }
            throw cancelled
        } catch (_: Exception) {
            mutable.update { it.copy(
                creatingPersonalRecipe = false,
                personalRecipeError = "Рецепт сохранён. Не удалось подтвердить загрузку фото. Можно повторить только загрузку.",
            ) }
            return
        }
        finishCreatedRecipe(updated, onCreated)
    }

    private fun rememberConfirmedRecipe(recipe: PlanningRecipe) {
        mutable.update { it.copy(recipes = it.recipes.orEmpty().filterNot { old -> old.id == recipe.id } + recipe) }
    }

    private suspend fun finishCreatedRecipe(recipe: PlanningRecipe, onCreated: () -> Unit) {
        rememberConfirmedRecipe(recipe)
        try {
            val catalog = api.catalog().items
            mutable.update { it.copy(recipes = (listOf(recipe) + catalog).distinctBy(PlanningRecipe::id)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // The confirmed recipe remains in the list even when the catalog cannot be refreshed.
        } finally {
            mutable.update { it.copy(
                creatingPersonalRecipe = false,
                personalRecipeAwaitingPhoto = null,
                personalRecipeDraft = null,
                personalRecipeParseError = null,
            ) }
        }
        onCreated()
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
