package com.example.healtapp.features.meal.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.features.nutrition.presentation.nutritionMealSlotTime
import com.example.healtapp.features.nutrition.presentation.nutritionRecordDate
import com.example.healtapp.features.nutrition.presentation.nutritionWriteTime
import com.example.healtapp.data.network.dto.meal.FoodCatalogItemDto
import com.example.healtapp.data.network.dto.meal.FoodCatalogSearchResponseDto
import com.example.healtapp.data.network.dto.meal.FoodCatalogUpsertRequestDto
import com.example.healtapp.data.network.dto.meal.MealCreateRequestDto
import com.example.healtapp.data.network.dto.meal.MealDto
import com.example.healtapp.data.network.dto.meal.SavedDishCreateRequestDto
import com.example.healtapp.data.network.dto.meal.SavedDishDto
import com.example.healtapp.data.preferences.PendingMealOp
import com.example.healtapp.data.preferences.PendingSyncStore
import com.example.healtapp.data.sync.PendingSyncFlusher
import com.example.healtapp.domain.repository.AiRepository
import com.example.healtapp.domain.repository.MealRepository
import com.example.healtapp.domain.repository.ProfileRepository
import com.example.healtapp.core.common.Constants
import com.example.healtapp.core.common.NutritionTargetsCalculator
import com.example.healtapp.data.network.dto.profile.ProfileDto
import com.example.healtapp.features.meal.DishIngredient
import com.example.healtapp.features.meal.DishIngredientFactory
import com.example.healtapp.features.meal.DishIngredientsJson
import com.example.healtapp.features.meal.DishIngredientsPayload
import com.example.healtapp.features.meal.util.FatSecretParse
import com.example.healtapp.features.meal.util.FatSecretServingOption
import java.io.File
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.currentCoroutineContext
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@HiltViewModel
class MealViewModel @Inject constructor(
    private val repository: MealRepository,
    private val aiRepository: AiRepository,
    private val profileRepository: ProfileRepository,
    private val pendingSyncStore: PendingSyncStore,
    private val replayGate: com.example.healtapp.data.network.offline.OfflineReplayGate,
    private val pendingSyncFlusher: PendingSyncFlusher,
    private val favorites: com.example.healtapp.data.preferences.FoodFavorites,
) : ViewModel() {

    companion object {
        val displayMealTypes = listOf("Завтрак", "Обед", "Перекус", "Ужин")

        fun apiMealTypeFromDisplay(display: String): String = when (display) {
            "Завтрак" -> "breakfast"
            "Обед" -> "lunch"
            "Перекус", "Полдник" -> "snack"
            "Ужин" -> "dinner"
            "Напиток" -> "drink"
            else -> display.lowercase().trim().takeIf { it in API_TYPES } ?: "snack"
        }

        fun displayMealTypeFromApi(api: String): String = when (api.lowercase()) {
            "breakfast" -> "Завтрак"
            "lunch" -> "Обед"
            "dinner" -> "Ужин"
            "snack" -> "Перекус"
            "drink" -> "Напиток"
            else -> api.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }

        private val API_TYPES = setOf("breakfast", "lunch", "dinner", "snack", "drink")

        private const val DEFAULT_AGE_YEARS = 30
        private const val DEFAULT_HEIGHT_CM = 170f
        private const val DEFAULT_WEIGHT_KG = 70f
    }

    private var lastExplicitSearch: String? = null
    private var lastLocalSearch: String? = null
    private var searchGeneration = 0L
    private val searchCache = object : LinkedHashMap<String, FoodCatalogSearchResponseDto>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, FoodCatalogSearchResponseDto>): Boolean =
            size > 24
    }

    private val _uiState = MutableStateFlow(MealUiState())
    val uiState: StateFlow<MealUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            applyNutritionTargetsFromProfile(profileRepository.getMyProfile().getOrNull())
        }
        loadMeals()
        viewModelScope.launch {
            AppRefreshBus.events.collect { loadMeals() }
        }
    }

    fun clearSnackMessage() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    fun refresh() {
        loadMeals()
    }

    fun saveNutritionTargets(
        calories: Int,
        proteinG: Float,
        fatG: Float,
        carbsG: Float,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingTargets = true, error = null) }
            val result = profileRepository.updateNutritionTargets(
                targetDailyCalories = calories,
                targetProteinG = proteinG,
                targetFatG = fatG,
                targetCarbsG = carbsG,
            )
            result.onSuccess {
                AppRefreshBus.notifyDataChanged()
                _uiState.update {
                    it.copy(
                        isSavingTargets = false,
                        caloriesTarget = calories,
                        targetProteinG = proteinG,
                        targetFatG = fatG,
                        targetCarbsG = carbsG,
                        snackMessage = "Ориентиры сохранены",
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(
                        isSavingTargets = false,
                        snackMessage = e.message ?: "Не удалось сохранить",
                    )
                }
            }
        }
    }

    private var searchJob: kotlinx.coroutines.Job? = null
    private var libraryJob: kotlinx.coroutines.Job? = null
    private var libraryUser: Int? = null

    fun refreshFoodLibrary() {
        libraryJob?.cancel()
        libraryJob = viewModelScope.launch {
            _uiState.update { it.copy(loadingLibrary = true, libraryError = null) }
            val user = profileRepository.getMyProfile().getOrNull()?.user_id
            ensureActive()
            if (user != libraryUser) {
                invalidateFoodSearch()
                searchCache.clear()
                _uiState.update { it.copy(foodSearchResults = emptyList(), foodSearchNextOffset = null, isFoodSearchLoading = false) }
                _uiState.update { it.copy(favoriteFoods = emptyList(), myFoods = emptyList(), recentQueries = emptyList()) }
                libraryUser = user
            }
            val saved = user?.let { runCatching { favorites.load(it) }.getOrNull() }
            val foods = repository.myFoods()
            ensureActive()
            _uiState.update { it.copy(
                myFoods = foods.getOrNull() ?: it.myFoods,
                favoriteFoods = saved ?: it.favoriteFoods,
                loadingLibrary = false,
                libraryError = when {
                    foods.isFailure -> "Не удалось загрузить мои продукты"
                    saved == null -> "Избранное недоступно"
                    else -> null
                },
            ) }
        }
    }

    fun toggleFavorite(item: FoodCatalogItemDto) {
        val user = libraryUser ?: return
        viewModelScope.launch {
            runCatching { favorites.toggle(user, item) }.onSuccess { updated ->
                if (libraryUser == user) _uiState.update { it.copy(favoriteFoods = updated) }
            }.onFailure { _uiState.update { it.copy(foodSearchError = "Не удалось обновить избранное") } }
        }
    }

    fun selectRecentMeal(meal: MealDto) {
        searchJob?.cancel()
        clearMealSearchSelection()
        _uiState.update { it.copy(
            draftMealSource = meal.source, draftMealPortionG = meal.portion_g, mealName = meal.name, calories = formatMealNumber(meal.calories),
            protein = formatMealNumber(meal.protein_g), fat = formatMealNumber(meal.fat_g),
            carbs = formatMealNumber(meal.carbs_g), caffeineMg = formatMealNumber(meal.caffeine_mg),
            isFoodSearchLoading = false, foodSearchError = null,
        ) }
    }

    fun focusMealSlot(displayType: String) {
        searchJob?.cancel()
        clearMealSearchSelection()
        refreshFoodLibrary()
        _uiState.update {
            it.copy(
                mealType = displayType,
                isFoodSearchLoading = false,
                mealName = "",
                calories = "",
                protein = "",
                fat = "",
                carbs = "",
                caffeineMg = "",
                foodSearchQuery = "",
                foodSearchResults = emptyList(),
                foodSearchError = null,
                servingOptions = emptyList(),
                selectedServingIndex = 0,
                portionMultiplier = 1f,
                error = null,
            )
        }
    }

    fun loadMeals() {
        viewModelScope.launch {
            pendingSyncFlusher.flush()
            val pending = pendingSyncStore.load()
            _uiState.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    pendingSyncCount = pending.hydration.size + pending.meals.size,
                )
            }

            val profileRes = profileRepository.getMyProfile()
            val targets = profileRes.getOrNull()
            applyNutritionTargetsFromProfile(targets)

            val savedRes = repository.listSavedDishes()
            val savedList = savedRes.getOrNull().orEmpty()

            val today = repository.getTodayMeal()
            val history = repository.getMealHistory()
            if (history.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = history.exceptionOrNull()?.message ?: "Ошибка истории",
                        mealHistoryLoadError = history.exceptionOrNull()?.message ?: "Не удалось загрузить историю питания",
                    )
                }
                return@launch
            }
            val list = history.getOrNull().orEmpty()
            val todayKey = LocalDate.now().toString()
            val todayMeals = list.filter { m -> nutritionRecordDate(m.meal_time)?.toString() == todayKey }
            val dayCals = todayMeals.sumOf { (it.calories ?: 0f).toDouble() }.toInt()
            val dayP = todayMeals.sumOf { (it.protein_g ?: 0f).toDouble() }.toFloat()
            val dayF = todayMeals.sumOf { (it.fat_g ?: 0f).toDouble() }.toFloat()
            val dayC = todayMeals.sumOf { (it.carbs_g ?: 0f).toDouble() }.toFloat()
            val dayCaf = todayMeals.sumOf { (it.caffeine_mg ?: 0f).toDouble() }.toFloat()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    todayMeal = today.getOrNull(),
                    mealHistory = list,
                    mealHistoryLoaded = true,
                    mealHistoryLoadError = null,
                    savedDishes = savedList,
                    dayCaloriesTotal = dayCals,
                    dayProteinTotal = dayP,
                    dayFatTotal = dayF,
                    dayCarbsTotal = dayC,
                    dayCaffeineTotal = dayCaf,
                    error = null,
                )
            }
        }
    }

    private fun invalidateFoodSearch() {
        searchGeneration++
        searchJob?.cancel()
        lastExplicitSearch = null
        lastLocalSearch = null
    }

    fun updateFoodSearchQuery(value: String) {
        invalidateFoodSearch()
        _uiState.update { it.copy(foodSearchQuery = value, foodSearchError = null,
            foodSearchResults = emptyList(), isFoodSearchLoading = false, foodSearchNextOffset = null, foodSearchRemoteStatus = null) }
    }

    fun clearFoodSearch() = updateFoodSearchQuery("")

    fun searchFoodByNameDebounced() {
        val q = _uiState.value.foodSearchQuery.trim()
        if (q.length < 2) return
        if (!shouldRunLocalSearch(q, lastExplicitSearch) || q == lastLocalSearch) return
        lastLocalSearch = q
        startFoodSearch(q, remote = false)
    }

    fun searchFoodByNameNow() {
        val q = _uiState.value.foodSearchQuery.trim()
        if (q.length < 2) {
            _uiState.update { it.copy(foodSearchError = "Введите минимум 2 символа") }
            return
        }
        if (_uiState.value.isFoodSearchLoading && lastExplicitSearch == q) return
        if (isFoodProviderCoolingDown()) return
        lastExplicitSearch = q
        startFoodSearch(q, remote = true)
    }

    fun loadMoreFoodResults() {
        val state = _uiState.value
        val offset = state.foodSearchNextOffset ?: return
        if (state.isFoodSearchLoading) return
        val query = state.foodSearchQuery.trim()
        if (query.length < 2) return
        startFoodSearch(query, remote = lastExplicitSearch == query, offset = offset)
    }

    private fun isFoodProviderCoolingDown(): Boolean =
        android.os.SystemClock.elapsedRealtime() < _uiState.value.foodSearchRetryAtMillis

    private fun nextFoodSearchRetryAt(status: String?, previous: Long): Long {
        val delayMillis = foodProviderRetryDelayMillis(status)
        return if (delayMillis == 0L) previous else
            maxOf(previous, android.os.SystemClock.elapsedRealtime() + delayMillis)
    }

    private fun startFoodSearch(query: String, remote: Boolean, offset: Int = 0) {
        if (remote && isFoodProviderCoolingDown()) return
        searchJob?.cancel()
        val generation = ++searchGeneration
        _uiState.update { it.copy(
            isFoodSearchLoading = true,
            foodSearchError = null,
            foodSearchNextOffset = if (offset > 0) offset else null,
        ) }
        searchJob = viewModelScope.launch { executeFoodSearch(query, remote, offset, generation) }
    }

    private suspend fun executeFoodSearch(q: String, remote: Boolean, offset: Int, generation: Long) {
        val key = foodSearchCacheKey(q, remote)
        if (remote && offset == 0) {
            _uiState.update { it.copy(recentQueries = recordExplicitFoodQuery(q, it.recentQueries)) }
        }
        val cached = if (!remote && offset == 0) searchCache[key] else null
        val result = cached?.let { Result.success(it) }
            ?: repository.searchFoodCatalog(q, remote = remote, limit = FOOD_CATALOG_PAGE_SIZE, offset = offset)
        currentCoroutineContext().ensureActive()
        if (generation != searchGeneration || _uiState.value.foodSearchQuery.trim() != q) return
        result.onSuccess { response ->
            if (!remote && offset == 0 && cacheFoodSearchResult(response.items.size, response.remote_status)) {
                searchCache[key] = response
            }
            _uiState.update { state ->
                val page = applyFoodCatalogPage(state.foodSearchResults, offset, response)
                state.copy(
                    isFoodSearchLoading = false,
                    foodSearchResults = page.items,
                    foodSearchNextOffset = page.nextOffset,
                    foodSearchRemoteStatus = response.remote_status ?: if (remote) "success" else "local_only",
                    foodSearchRetryAtMillis = nextFoodSearchRetryAt(response.remote_status, state.foodSearchRetryAtMillis),
                    foodSearchError = when {
                        response.remote_status == "rate_limited" -> "Внешний каталог ограничил запросы. Попробуй позже."
                        response.remote_status == "unavailable" -> "Внешний каталог недоступен. Попробуй позже."
                        page.items.isNotEmpty() -> null
                        !remote -> "Нет локальных совпадений. Нажми «Искать в каталоге»."
                        else -> "Ничего не найдено."
                    },
                )
            }
        }.onFailure { cause ->
            val status = when ((cause as? retrofit2.HttpException)?.code()) {
                429 -> "rate_limited"
                503 -> "unavailable"
                else -> if (remote) "unavailable" else null
            }
            _uiState.update { it.copy(
                isFoodSearchLoading = false,
                foodSearchRemoteStatus = status ?: it.foodSearchRemoteStatus,
                foodSearchRetryAtMillis = nextFoodSearchRetryAt(status, it.foodSearchRetryAtMillis),
                foodSearchError = "Не удалось загрузить каталог. Попробуй ещё раз.",
            ) }
        }
    }

    fun searchBarcodeForDishTemplate(barcode: String, onAdded: (DishIngredient) -> Unit) {
        val code = barcode.trim()
        if (code.length < 4) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            repository.getFoodByBarcode(code)
                .onSuccess { item ->
                    val template = DishIngredientFactory.fromCatalogItem(item)
                    _uiState.update { it.copy(isFoodSearchLoading = false) }
                    onAdded(template)
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isFoodSearchLoading = false,
                            foodSearchError = e.message ?: "Продукт по штрихкоду не найден",
                        )
                    }
                }
        }
    }

    fun searchFoodByBarcode(barcode: String) {
        val code = barcode.trim()
        if (code.length < 4) {
            _uiState.update { it.copy(foodSearchError = "Введите штрихкод") }
            return
        }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            val result = repository.getFoodByBarcode(code)
            ensureActive()
            result.onSuccess { item -> applyCatalogItem(item) }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isFoodSearchLoading = false,
                            foodSearchError = e.message ?: "Продукт по штрихкоду не найден",
                        )
                    }
                    searchFoodsFallbackQuery(code)
                }
        }
    }

    private suspend fun searchFoodsFallbackQuery(query: String) {
        val result = repository.searchFoodCatalog(query)
        currentCoroutineContext().ensureActive()
        result.onSuccess { response ->
                val hits = response.items
                if (hits.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            foodSearchResults = hits.take(8),
                            foodSearchNextOffset = null,
                            foodSearchError = "По штрихкоду не найдено; варианты по поиску «$query»:",
                        )
                    }
                }
            }
    }

    fun applyFoodFromSearch(item: FoodCatalogItemDto) {
        searchJob?.cancel()
        if (!resolveSelectedFood(item.id, item.source, item.barcode)) {
            applyCatalogItem(item)
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            val resolved = repository.getFoodByBarcode(requireNotNull(item.barcode))
            currentCoroutineContext().ensureActive()
            applyCatalogItem(resolved.getOrDefault(item))
            if (resolved.isFailure) {
                _uiState.update { it.copy(snackMessage = "Продукт выбран, но сохранить его в каталог не удалось") }
            }
        }
    }

    fun fetchIngredientTemplate(item: FoodCatalogItemDto, onResult: (DishIngredient) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            val resolved = if (item.id != null || item.barcode.isNullOrBlank()) {
                Result.success(item)
            } else {
                repository.getFoodByBarcode(item.barcode)
            }
            resolved
                .onSuccess { catalogItem ->
                    val template = DishIngredientFactory.fromCatalogItem(catalogItem)
                    _uiState.update { it.copy(isFoodSearchLoading = false) }
                    onResult(template)
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isFoodSearchLoading = false,
                            foodSearchError = e.message ?: "Ошибка загрузки",
                        )
                    }
                }
        }
    }

    fun openMacroCompletionSheet() {
        _uiState.update { it.copy(showMacroCompletionSheet = true) }
    }

    fun dismissMacroCompletionSheet() {
        _uiState.update {
            it.copy(
                showMacroCompletionSheet = false,
                macroCompletionProtein = "",
                macroCompletionFat = "",
                macroCompletionCarbs = "",
            )
        }
    }

    fun openAddCustomFoodSheet() {
        _uiState.update { it.copy(showAddCustomFoodSheet = true) }
    }

    fun dismissAddCustomFoodSheet() {
        _uiState.update { it.copy(showAddCustomFoodSheet = false) }
    }

    fun updateMacroCompletionProtein(value: String) {
        _uiState.update { it.copy(macroCompletionProtein = value) }
    }

    fun updateMacroCompletionFat(value: String) {
        _uiState.update { it.copy(macroCompletionFat = value) }
    }

    fun updateMacroCompletionCarbs(value: String) {
        _uiState.update { it.copy(macroCompletionCarbs = value) }
    }

    fun saveMacroCompletion(onSaved: () -> Unit = {}) {
        val state = _uiState.value
        val item = state.selectedCatalogItem ?: return
        val protein = state.macroCompletionProtein.toFloatOrNull()
        val fat = state.macroCompletionFat.toFloatOrNull()
        val carbs = state.macroCompletionCarbs.toFloatOrNull()
        if (protein == null || fat == null || carbs == null) {
            _uiState.update { it.copy(foodSearchError = "Укажите белки, жиры и углеводы на 100 г") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCatalogSaving = true, foodSearchError = null) }
            val request = FoodCatalogUpsertRequestDto(
                barcode = item.barcode,
                name = item.name,
                brand = item.brand,
                calories100g = item.calories100g ?: state.calories.toFloatOrNull(),
                proteinG100g = protein,
                fatG100g = fat,
                carbsG100g = carbs,
                offImageUrl = item.imageUrl,
            )
            val result = if (item.id != null) {
                repository.updateFoodCatalogItem(item.id, request)
            } else {
                repository.createFoodCatalogItem(
                    name = item.name,
                    barcode = item.barcode,
                    brand = item.brand,
                    calories100g = request.calories100g,
                    proteinG100g = protein,
                    fatG100g = fat,
                    carbsG100g = carbs,
                    offImageUrl = item.imageUrl,
                )
            }
            result
                .onSuccess { saved ->
                    applyCatalogItem(saved, forceComplete = true)
                    _uiState.update {
                        it.copy(
                            isCatalogSaving = false,
                            showMacroCompletionSheet = false,
                            macroCompletionProtein = "",
                            macroCompletionFat = "",
                            macroCompletionCarbs = "",
                            snackMessage = "КБЖУ сохранено — при следующем поиске подтянется автоматически",
                        )
                    }
                    onSaved()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isCatalogSaving = false,
                            foodSearchError = e.message ?: "Не удалось сохранить КБЖУ",
                        )
                    }
                }
        }
    }

    fun saveCustomFood(
        name: String,
        barcode: String?,
        brand: String?,
        calories100g: Float?,
        proteinG100g: Float?,
        fatG100g: Float?,
        carbsG100g: Float?,
        photoFile: File?,
        onSaved: () -> Unit = {},
    ) {
        if (name.isBlank()) {
            _uiState.update { it.copy(foodSearchError = "Укажите название продукта") }
            return
        }
        if (calories100g == null || proteinG100g == null || fatG100g == null || carbsG100g == null) {
            _uiState.update { it.copy(foodSearchError = "Заполните КБЖУ на 100 г") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCatalogSaving = true, foodSearchError = null) }
            repository.createFoodCatalogItem(
                name = name.trim(),
                barcode = barcode?.trim()?.takeIf { it.isNotBlank() },
                brand = brand?.trim()?.takeIf { it.isNotBlank() },
                calories100g = calories100g,
                proteinG100g = proteinG100g,
                fatG100g = fatG100g,
                carbsG100g = carbsG100g,
                photoFile = photoFile,
            )
                .onSuccess { saved ->
                    applyCatalogItem(saved, forceComplete = true)
                    refreshFoodLibrary()
                    _uiState.update {
                        it.copy(
                            isCatalogSaving = false,
                            showAddCustomFoodSheet = false,
                            snackMessage = "Продукт добавлен в каталог",
                        )
                    }
                    onSaved()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isCatalogSaving = false,
                            foodSearchError = e.message ?: "Не удалось сохранить продукт",
                        )
                    }
                }
        }
    }

    private fun applyCatalogItem(item: FoodCatalogItemDto, forceComplete: Boolean = false) {
        val needsCompletion = !forceComplete && item.needsCompletion
        val option = FatSecretServingOption(
            servingId = item.id?.toString(),
            description = "100 г",
            calories = item.calories100g,
            proteinG = item.proteinG100g,
            fatG = item.fatG100g,
            carbsG = item.carbsG100g,
            metricGrams = 100f,
        )
        val servings = listOf(option)
        val macros = macrosFromServing(option, _uiState.value.portionMultiplier)
        _uiState.update { state ->
            state.copy(
                isFoodSearchLoading = false,
                mealName = item.name,
                servingOptions = servings,
                selectedServingIndex = 0,
                calories = macros.calories,
                protein = if (needsCompletion) "" else macros.protein,
                fat = if (needsCompletion) "" else macros.fat,
                carbs = if (needsCompletion) "" else macros.carbs,
                foodSearchResults = emptyList(),
                foodSearchError = if (needsCompletion) "У продукта только калории — дополните БЖУ" else null,
                selectedCatalogItem = item,
                draftMealSource = item.source,
                draftMealPortionG = null,
                foodSearchNextOffset = null,
                showMacroCompletionSheet = needsCompletion,
                macroCompletionProtein = if (needsCompletion) state.macroCompletionProtein else "",
                macroCompletionFat = if (needsCompletion) state.macroCompletionFat else "",
                macroCompletionCarbs = if (needsCompletion) state.macroCompletionCarbs else "",
            )
        }
    }

    fun filteredSavedDishes(query: String): List<SavedDishDto> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        return _uiState.value.savedDishes.filter { it.name.lowercase().contains(q) }
    }

    fun clearMealSearchSelection() {
        _uiState.update {
            it.copy(
                mealName = "",
                calories = "",
                protein = "",
                fat = "",
                carbs = "",
                servingOptions = emptyList(),
                portionMultiplier = 1f,
                selectedServingIndex = 0,
                selectedCatalogItem = null,
                draftMealSource = null,
                draftMealPortionG = null,
                showMacroCompletionSheet = false,
            )
        }
    }

    fun addSelectedFoodToDiary(date: LocalDate = LocalDate.now(), onSuccess: () -> Unit = {}) {
        if (_uiState.value.isSaving) return
        val state = _uiState.value
        if (state.mealName.isBlank()) {
            _uiState.update { it.copy(error = "Сначала выберите продукт из списка или по штрихкоду") }
            return
        }
        if (state.selectedCatalogItem?.needsCompletion == true &&
            (state.protein.isBlank() || state.fat.isBlank() || state.carbs.isBlank())
        ) {
            _uiState.update {
                it.copy(
                    error = "Дополните БЖУ и сохраните в каталог",
                    showMacroCompletionSheet = true,
                )
            }
            return
        }
        val at = nutritionWriteTime(date, priorDayTime = nutritionMealSlotTime(apiMealTypeFromDisplay(state.mealType)))
            ?: return
        val request = buildCreateRequest(at)
        viewModelScope.launch {
            val scope = replayGate.currentScope()
            _uiState.update { it.copy(isSaving = true, error = null) }
            val operationId = java.util.UUID.randomUUID().toString()
            repository.createMeal(request, operationId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            mealName = "",
                            calories = "",
                            protein = "",
                            fat = "",
                            carbs = "",
                            caffeineMg = "",
                            servingOptions = emptyList(),
                            draftMealSource = null,
                            draftMealPortionG = null,
                            selectedCatalogItem = null,
                            foodSearchNextOffset = null,
                            portionMultiplier = 1f,
                            selectedServingIndex = 0,
                            foodSearchResults = emptyList(),
                            snackMessage = "Добавлено в «${state.mealType}»",
                            progressCelebrateToken = it.progressCelebrateToken + 1,
                        )
                    }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                    onSuccess()
                }
                .onFailure { handleMealCreateFailure(it, request, scope, operationId) }
        }
    }

    fun saveDishWithIngredients(
        name: String,
        mealTypeDisplay: String?,
        ingredients: List<DishIngredient>,
    ) {
        val templates = ingredients
            .filter { it.name.isNotBlank() }
            .map { if (it.isTemplate) it.copy(grams = 0f) else it }
        val totals = DishIngredientsPayload(templates.map { it.per100gPreview() }).referencePer100g()
        viewModelScope.launch {
            val body = SavedDishCreateRequestDto(
                name = name,
                meal_type = mealTypeDisplay?.let { apiMealTypeFromDisplay(it) },
                calories = totals.calories.takeIf { it > 0f },
                protein_g = totals.protein.takeIf { it > 0f },
                fat_g = totals.fat.takeIf { it > 0f },
                carbs_g = totals.carbs.takeIf { it > 0f },
                notes = DishIngredientsJson.encode(templates),
            )
            repository.createSavedDish(body)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Блюдо «$name» сохранено") }
                    loadMeals()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось сохранить блюдо") }
                }
        }
    }

    fun updateDishWithIngredients(
        id: Int,
        name: String,
        mealTypeDisplay: String?,
        ingredients: List<DishIngredient>,
    ) {
        val templates = ingredients
            .filter { it.name.isNotBlank() }
            .map { if (it.isTemplate) it.copy(grams = 0f) else it }
        val totals = DishIngredientsPayload(templates.map { it.per100gPreview() }).referencePer100g()
        viewModelScope.launch {
            val body = SavedDishCreateRequestDto(
                name = name,
                meal_type = mealTypeDisplay?.let { apiMealTypeFromDisplay(it) },
                calories = totals.calories.takeIf { it > 0f },
                protein_g = totals.protein.takeIf { it > 0f },
                fat_g = totals.fat.takeIf { it > 0f },
                carbs_g = totals.carbs.takeIf { it > 0f },
                notes = DishIngredientsJson.encode(templates),
            )
            repository.updateSavedDish(id, body)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Блюдо «$name» обновлено") }
                    loadMeals()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось обновить блюдо") }
                }
        }
    }

    fun duplicateSavedDish(dish: SavedDishDto) {
        viewModelScope.launch {
            val body = SavedDishCreateRequestDto(
                name = "${dish.name} (копия)",
                meal_type = dish.meal_type,
                calories = dish.calories,
                protein_g = dish.protein_g,
                fat_g = dish.fat_g,
                carbs_g = dish.carbs_g,
                notes = dish.notes,
            )
            repository.createSavedDish(body)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Копия блюда создана") }
                    loadMeals()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось скопировать блюдо") }
                }
        }
    }

    fun addSavedDishToDiaryFromIngredients(
        dishName: String,
        mealSlotDisplay: String,
        ingredients: List<DishIngredient>,
        date: LocalDate = LocalDate.now(),
        onSuccess: () -> Unit = {},
    ) {
        if (_uiState.value.isSaving) return
        val slot = apiMealTypeFromDisplay(mealSlotDisplay.ifBlank { "Завтрак" })
        val at = nutritionWriteTime(date, priorDayTime = nutritionMealSlotTime(slot)) ?: return
        val scaled = ingredients.map { it.withScaledMacros() }
        val totals = DishIngredientsPayload(scaled).totals()
        viewModelScope.launch {
            val scope = replayGate.currentScope()
            val request = MealCreateRequestDto(
                meal_type = slot,
                name = dishName,
                calories = totals.calories.takeIf { it > 0f },
                protein_g = totals.protein.takeIf { it > 0f },
                fat_g = totals.fat.takeIf { it > 0f },
                carbs_g = totals.carbs.takeIf { it > 0f },
                meal_time = at,
                source = "saved_dish",
                notes = DishIngredientsJson.encode(scaled),
            )
            _uiState.update { it.copy(isSaving = true, error = null) }
            val operationId = java.util.UUID.randomUUID().toString()
            repository.createMeal(request, operationId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSaving = false, snackMessage = "«$dishName» добавлено")
                    }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                    onSuccess()
                }
                .onFailure { handleMealCreateFailure(it, request, scope, operationId) }
        }
    }

    fun addSavedDishToDiary(dish: SavedDishDto, onSuccess: () -> Unit = {}) {
        val ingredients = DishIngredientFactory.templatesForApply(DishIngredientsJson.decode(dish.notes))
        if (ingredients.isNotEmpty()) {
            val slot = dish.meal_type?.let { displayMealTypeFromApi(it) } ?: "Завтрак"
            addSavedDishToDiaryFromIngredients(dish.name, slot, ingredients, onSuccess = onSuccess)
            return
        }
        viewModelScope.launch {
            val scope = replayGate.currentScope()
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            val slot = dish.meal_type?.let { displayMealTypeFromApi(it) } ?: _uiState.value.mealType
            val request = MealCreateRequestDto(
                meal_type = apiMealTypeFromDisplay(slot.ifBlank { "Завтрак" }),
                name = dish.name,
                calories = dish.calories,
                protein_g = dish.protein_g,
                fat_g = dish.fat_g,
                carbs_g = dish.carbs_g,
                meal_time = LocalDateTime.now().format(formatter),
                source = "saved_dish",
            )
            _uiState.update { it.copy(isSaving = true, error = null) }
            val operationId = java.util.UUID.randomUUID().toString()
            repository.createMeal(request, operationId)
                .onSuccess {
                    _uiState.update {
                        it.copy(isSaving = false, snackMessage = "«${dish.name}» добавлено")
                    }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                    onSuccess()
                }
                .onFailure { handleMealCreateFailure(it, request, scope, operationId) }
        }
    }

    private fun applyFoodDetail(detailJson: com.google.gson.JsonObject) {
        val parsed = FatSecretParse.parseFoodDetail(detailJson)
            ?: run {
                _uiState.update {
                    it.copy(isFoodSearchLoading = false, foodSearchError = "Нет данных о порции")
                }
                return
            }
        val servings = parsed.servings.ifEmpty {
            listOf(
                FatSecretServingOption(
                    servingId = null,
                    description = "Порция",
                    calories = null,
                    proteinG = null,
                    fatG = null,
                    carbsG = null,
                ),
            )
        }
        _uiState.update { state ->
            val index = 0
            val macros = macrosFromServing(servings[index], state.portionMultiplier)
            state.copy(
                isFoodSearchLoading = false,
                mealName = parsed.foodName,
                draftMealSource = "fatsecret",
                draftMealPortionG = null,
                selectedCatalogItem = null,
                foodSearchNextOffset = null,
                servingOptions = servings,
                selectedServingIndex = index,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs,
                foodSearchResults = emptyList(),
                foodSearchError = null,
                snackMessage = null,
            )
        }
    }

    fun selectServing(index: Int) {
        val state = _uiState.value
        if (index !in state.servingOptions.indices) return
        val macros = macrosFromServing(state.servingOptions[index], state.portionMultiplier)
        _uiState.update {
            it.copy(
                selectedServingIndex = index,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs,
            )
        }
    }

    fun updatePortionMultiplier(multiplier: Float) {
        if (!multiplier.isFinite()) return
        val mult = multiplier.coerceIn(MIN_MEAL_PORTION_MULTIPLIER, MAX_MEAL_PORTION_MULTIPLIER)
        val state = _uiState.value
        val serving = state.servingOptions.getOrNull(state.selectedServingIndex) ?: return
        val macros = macrosFromServing(serving, mult)
        _uiState.update {
            it.copy(
                portionMultiplier = mult,
                calories = macros.calories,
                protein = macros.protein,
                fat = macros.fat,
                carbs = macros.carbs,
            )
        }
    }

    private data class MacroStrings(
        val calories: String,
        val protein: String,
        val fat: String,
        val carbs: String,
    )

    private fun macrosFromServing(serving: FatSecretServingOption, multiplier: Float): MacroStrings {
        fun scale(v: Float?, intFmt: Boolean = false): String {
            if (v == null) return ""
            val scaled = v * multiplier
            return if (intFmt) "%.0f".format(scaled) else "%.1f".format(scaled)
        }
        return MacroStrings(
            calories = scale(serving.calories, intFmt = true),
            protein = scale(serving.proteinG),
            fat = scale(serving.fatG),
            carbs = scale(serving.carbsG),
        )
    }

    fun applySavedDish(dish: SavedDishDto) {
        _uiState.update {
            it.copy(
                mealType = dish.meal_type?.let { t -> displayMealTypeFromApi(t) } ?: it.mealType,
                mealName = dish.name,
                draftMealSource = null,
                draftMealPortionG = null,
                selectedCatalogItem = null,
                calories = dish.calories?.let { v -> "%.0f".format(v) } ?: "",
                protein = dish.protein_g?.let { v -> "%.1f".format(v) } ?: "",
                fat = dish.fat_g?.let { v -> "%.1f".format(v) } ?: "",
                carbs = dish.carbs_g?.let { v -> "%.1f".format(v) } ?: "",
                servingOptions = emptyList(),
                portionMultiplier = 1f,
                snackMessage = "Блюдо «${dish.name}» в форме",
            )
        }
    }

    fun saveCurrentAsSavedDish() {
        val s = _uiState.value
        val name = s.mealName.ifBlank { "Моё блюдо" }
        viewModelScope.launch {
            val body = SavedDishCreateRequestDto(
                name = name,
                meal_type = apiMealTypeFromDisplay(s.mealType.ifBlank { "Завтрак" }),
                calories = s.calories.toFloatOrNull(),
                protein_g = s.protein.toFloatOrNull(),
                fat_g = s.fat.toFloatOrNull(),
                carbs_g = s.carbs.toFloatOrNull(),
                notes = "saved_from_form",
            )
            repository.createSavedDish(body)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Блюдо сохранено") }
                    loadMeals()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось сохранить блюдо") }
                }
        }
    }

    fun deleteSavedDish(id: Int) {
        viewModelScope.launch {
            repository.deleteSavedDish(id)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Удалено из сохранённых") }
                    loadMeals()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось удалить") }
                }
        }
    }

    fun copyYesterdayMeals() {
        val src = LocalDate.now().minusDays(1).toString()
        viewModelScope.launch {
            repository.copyMealsFromDay(src, null)
                .onSuccess { res ->
                    val n = res.copied
                    _uiState.update {
                        it.copy(snackMessage = if (n == 0) "Вчера не было записей" else "Скопировано приёмов: $n")
                    }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось скопировать") }
                }
        }
    }

    fun copyYesterdaySlot(apiType: String) {
        val yesterday = LocalDate.now().minusDays(1).toString()
        viewModelScope.launch {
            val source = _uiState.value.mealHistory.filter {
                it.meal_time.take(10) == yesterday && it.meal_type.equals(apiType, ignoreCase = true)
            }
            if (source.isEmpty()) {
                _uiState.update { it.copy(snackMessage = "Вчера этого приёма не было") }
                return@launch
            }
            var copied = 0
            source.forEach { meal ->
                val request = MealCreateRequestDto(
                    meal_type = apiType,
                    name = meal.name,
                    calories = meal.calories,
                    protein_g = meal.protein_g,
                    fat_g = meal.fat_g,
                    carbs_g = meal.carbs_g,
                    caffeine_mg = meal.caffeine_mg,
                    meal_time = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    notes = meal.notes,
                    source = "repeat",
                )
                if (repository.createMeal(request).isSuccess) copied++
            }
            _uiState.update {
                it.copy(snackMessage = if (copied == 0) "Не удалось повторить" else "Повторили: $copied")
            }
            loadMeals()
            AppRefreshBus.notifyDataChanged()
        }
    }

    fun repeatMealInSlot(meal: MealDto, slotApiType: String) {
        viewModelScope.launch {
            val request = MealCreateRequestDto(
                meal_type = slotApiType.ifBlank { meal.meal_type },
                name = meal.name,
                calories = meal.calories,
                protein_g = meal.protein_g,
                fat_g = meal.fat_g,
                carbs_g = meal.carbs_g,
                caffeine_mg = meal.caffeine_mg,
                meal_time = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                notes = meal.notes,
                source = "repeat",
            )
            repository.createMeal(request)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Добавлено: ${meal.name}") }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update { it.copy(error = e.message ?: "Не удалось повторить блюдо") }
                }
        }
    }

    fun updateMealType(value: String) {
        _uiState.update { it.copy(mealType = value) }
    }

    fun updateMealName(value: String) {
        _uiState.update { it.copy(mealName = value, draftMealSource = null, draftMealPortionG = null, selectedCatalogItem = null, selectedServingIndex = -1, portionMultiplier = 1f) }
    }

    fun updateCalories(value: String) {
        _uiState.update { it.copy(calories = value, draftMealPortionG = null, selectedServingIndex = -1, portionMultiplier = 1f) }
    }

    fun updateProtein(value: String) {
        _uiState.update { it.copy(protein = value, draftMealPortionG = null, selectedServingIndex = -1, portionMultiplier = 1f) }
    }

    fun updateFat(value: String) {
        _uiState.update { it.copy(fat = value, draftMealPortionG = null, selectedServingIndex = -1, portionMultiplier = 1f) }
    }

    fun updateCarbs(value: String) {
        _uiState.update { it.copy(carbs = value, draftMealPortionG = null, selectedServingIndex = -1, portionMultiplier = 1f) }
    }

    fun updateCaffeine(value: String) {
        _uiState.update { it.copy(caffeineMg = value) }
    }

    private fun buildCreateRequest(mealTimeIso: String): MealCreateRequestDto {
        val state = _uiState.value
        val apiType = apiMealTypeFromDisplay(state.mealType.ifBlank { "Завтрак" })
        return MealCreateRequestDto(
            meal_type = apiType,
            name = state.mealName.ifBlank { "Прием пищи" },
            calories = parseMealNumber(state.calories),
            protein_g = parseMealNumber(state.protein),
            fat_g = parseMealNumber(state.fat),
            carbs_g = parseMealNumber(state.carbs),
            fiber_g = null,
            sugar_g = null,
            caffeine_mg = parseMealNumber(state.caffeineMg),
            water_ml = null,
            portion_g = foodPortionGrams(state.servingOptions.getOrNull(state.selectedServingIndex)?.metricGrams,
                state.portionMultiplier) ?: foodPortionGrams(state.draftMealPortionG, 1f),
            glycemic_load = null,
            meal_category = null,
            minutes_before_sleep = null,
            is_late_meal = null,
            meal_time = mealTimeIso,
            notes = null,
            source = foodDiarySource(state.draftMealSource),
        )
    }

    fun saveMeal() {
        viewModelScope.launch {
            val scope = replayGate.currentScope()
            val state = _uiState.value
            if (state.mealName.isBlank()) {
                _uiState.update { it.copy(error = "Укажите название блюда") }
                return@launch
            }
            val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
            val request = buildCreateRequest(LocalDateTime.now().format(formatter))

            _uiState.update { state.copy(isSaving = true, error = null) }

            val operationId = java.util.UUID.randomUUID().toString()
            repository.createMeal(request, operationId)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            mealName = "",
                            calories = "",
                            protein = "",
                            fat = "",
                            carbs = "",
                            caffeineMg = "",
                            servingOptions = emptyList(),
                            draftMealSource = null,
                            draftMealPortionG = null,
                            selectedCatalogItem = null,
                            foodSearchNextOffset = null,
                            portionMultiplier = 1f,
                            selectedServingIndex = 0,
                            error = null,
                            snackMessage = "Добавлено в дневник",
                        )
                    }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { handleMealCreateFailure(it, request, scope, operationId) }
        }
    }

    private suspend fun handleMealCreateFailure(
        cause: Throwable,
        request: MealCreateRequestDto,
        scope: com.example.healtapp.data.network.offline.OfflineScope?,
        operationId: String,
    ) {
        if (cause is kotlinx.coroutines.CancellationException) throw cause
        val canQueue = scope != null &&
            (cause is java.net.UnknownHostException || cause is java.net.ConnectException)
        val pending = if (canQueue) {
            try {
                pendingSyncStore.enqueueMeal(
                    PendingMealOp(
                        mealType = request.meal_type,
                        name = request.name,
                        calories = request.calories,
                        proteinG = request.protein_g,
                        fatG = request.fat_g,
                        carbsG = request.carbs_g,
                        caffeineMg = request.caffeine_mg,
                        mealTime = request.meal_time,
                        scope = scope,
                        id = operationId,
                        originalRequest = request,
                    ),
                )
                pendingSyncStore.pendingCount()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else null
        _uiState.update {
            it.copy(
                isSaving = false,
                error = when {
                    pending != null -> null
                    canQueue -> "Не удалось записать блюдо в локальную очередь"
                    cause is retrofit2.HttpException && cause.code() == 422 ->
                        "Сервер отклонил данные блюда. Проверьте поля и повторите попытку."
                    cause is java.io.IOException ->
                        "Сохранение не подтверждено. Проверьте дневник перед повторной отправкой."
                    else -> "Не удалось сохранить блюдо."
                },
                pendingSyncCount = pending ?: it.pendingSyncCount,
                snackMessage = if (pending != null) "Сохранено офлайн — отправим при появлении сети" else null,
            )
        }
    }


    fun updateMealRecord(id: Int, request: MealCreateRequestDto, onSaved: () -> Unit = {}) {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            repository.updateMeal(id, request)
                .onSuccess {
                    _uiState.update { it.copy(isSaving = false, snackMessage = "Запись обновлена") }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                    onSaved()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            error = e.message ?: "Не удалось обновить",
                        )
                    }
                }
        }
    }

    fun recognizeFoodFromText(text: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            aiRepository.recognizeFoodFromText(text)
                .onSuccess { response ->
                    val items = response.items
                    if (items.isNotEmpty()) {
                        if (items.size == 1) {
                            val first = items.first()
                            _uiState.update {
                                it.copy(
                                    isFoodSearchLoading = false,
                                    mealName = first.name,
                                    draftMealSource = null,
                                    draftMealPortionG = null,
                                    selectedCatalogItem = null,
                                    servingOptions = emptyList(),
                                    calories = formatMealNumber(first.calories.toFloat()),
                                    protein = formatMealNumber(first.protein.toFloat()),
                                    fat = formatMealNumber(first.fat.toFloat()),
                                    carbs = formatMealNumber(first.carbs.toFloat()),
                                    snackMessage = "Распознано: ${first.name}"
                                )
                            }
                        } else {
                            val totalCal = items.sumOf { it.calories }
                            val totalProt = items.sumOf { it.protein }
                            val totalFat = items.sumOf { it.fat }
                            val totalCarbs = items.sumOf { it.carbs }
                            val names = items.joinToString(", ") { it.name }
                            _uiState.update {
                                it.copy(
                                    isFoodSearchLoading = false,
                                    mealName = names.take(50) + if (names.length > 50) "..." else "",
                                    draftMealSource = null,
                                    draftMealPortionG = null,
                                    selectedCatalogItem = null,
                                    servingOptions = emptyList(),
                                    calories = formatMealNumber(totalCal.toFloat()),
                                    protein = formatMealNumber(totalProt.toFloat()),
                                    fat = formatMealNumber(totalFat.toFloat()),
                                    carbs = formatMealNumber(totalCarbs.toFloat()),
                                    snackMessage = "Распознано несколько продуктов"
                                )
                            }
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                isFoodSearchLoading = false,
                                foodSearchError = "Не удалось распознать еду из текста"
                            )
                        }
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isFoodSearchLoading = false,
                            foodSearchError = e.message ?: "Ошибка распознавания текста"
                        )
                    }
                }
        }
    }

    fun recognizeFoodFromPhoto(imageFile: java.io.File) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isFoodSearchLoading = true, foodSearchError = null) }
            val result = try { aiRepository.recognizeFood(imageFile) } finally { imageFile.delete() }
            ensureActive()
            result.onSuccess { response ->
                    val items = response.items
                    if (items.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isFoodSearchLoading = false,
                                foodSearchError = "Не удалось распознать еду на фото",
                            )
                        }
                        return@onSuccess
                    }
                    val name = if (items.size == 1) {
                        items.first().name
                    } else {
                        items.joinToString(", ") { it.name }.take(50)
                    }
                    val grams = items.sumOf { it.grams }
                    if (grams <= 0) {
                        _uiState.update { it.copy(isFoodSearchLoading = false, foodSearchError = "Не удалось определить массу порции") }
                        return@onSuccess
                    }
                    val scale = 100f / grams
                    applyCatalogItem(
                        FoodCatalogItemDto(
                            name = name,
                            calories100g = items.sumOf { it.calories }.toFloat() * scale,
                            proteinG100g = items.sumOf { it.protein }.toFloat() * scale,
                            fatG100g = items.sumOf { it.fat }.toFloat() * scale,
                            carbsG100g = items.sumOf { it.carbs }.toFloat() * scale,
                            source = "ai_photo",
                            isComplete = true,
                        ),
                        forceComplete = true,
                    )
                    updatePortionMultiplier(grams / 100f)
                    _uiState.update { it.copy(snackMessage = "Распознано: $name") }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isFoodSearchLoading = false,
                            foodSearchError = e.message ?: "Ошибка распознавания фото",
                        )
                    }
                }
        }
    }

    fun scanBarcode(barcode: String) {
        searchFoodByBarcode(barcode)
    }

    fun deleteMeal(id: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            repository.deleteMeal(id)
                .onSuccess {
                    _uiState.update { it.copy(snackMessage = "Запись удалена") }
                    loadMeals()
                    AppRefreshBus.notifyDataChanged()
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = e.message ?: "Не удалось удалить",
                        )
                    }
                }
        }
    }

    private fun applyNutritionTargetsFromProfile(profile: ProfileDto?) {
        val resolved = resolveNutritionTargets(profile)
        val targetsHint = nutritionTargetsHint(resolved)
        maybePersistComputedTargets(profile, resolved)
        val autoSnack = if (resolved.autoFilled) {
            "Подобрали ориентиры: ${resolved.calories} ккал, Б ${resolved.proteinG.toInt()} / Ж ${resolved.fatG.toInt()} / У ${resolved.carbsG.toInt()} г"
        } else {
            null
        }
        _uiState.update {
            it.copy(
                caloriesTarget = resolved.calories,
                targetProteinG = resolved.proteinG,
                targetFatG = resolved.fatG,
                targetCarbsG = resolved.carbsG,
                nutritionTargetsHint = targetsHint,
                snackMessage = if (resolved.autoFilled && it.nutritionTargetsHint != targetsHint) {
                    autoSnack
                } else {
                    it.snackMessage
                },
            )
        }
    }

    private data class ResolvedTargets(
        val calories: Int,
        val proteinG: Float,
        val fatG: Float,
        val carbsG: Float,
        val fromProfile: Boolean,
        val usedBodyDefaults: Boolean,
        val autoFilled: Boolean,
    )

    private fun resolveNutritionTargets(profile: ProfileDto?): ResolvedTargets {
        val storedCal = profile?.target_daily_calories?.takeIf { it > 0 }
        val storedP = profile?.target_protein_g?.takeIf { it > 0f }
        val storedF = profile?.target_fat_g?.takeIf { it > 0f }
        val storedC = profile?.target_carbs_g?.takeIf { it > 0f }
        val allStored = storedCal != null && storedP != null && storedF != null && storedC != null
        if (allStored) {
            return ResolvedTargets(
                calories = storedCal,
                proteinG = storedP,
                fatG = storedF,
                carbsG = storedC,
                fromProfile = true,
                usedBodyDefaults = false,
                autoFilled = false,
            )
        }

        val usedBodyDefaults = profile == null ||
            (profile.age ?: 0) < 1 ||
            (profile.height_cm ?: 0f) <= 0f ||
            (profile.weight_kg ?: 0f) <= 0f

        val age = profile?.age?.takeIf { it > 0 } ?: DEFAULT_AGE_YEARS
        val height = profile?.height_cm?.takeIf { it > 0f } ?: DEFAULT_HEIGHT_CM
        val weight = profile?.weight_kg?.takeIf { it > 0f } ?: DEFAULT_WEIGHT_KG

        val computed = NutritionTargetsCalculator.calculate(
            age = age,
            sex = profile?.sex ?: Constants.Sex.MALE,
            heightCm = height,
            weightKg = weight,
            activityLevel = profile?.activity_level ?: Constants.ActivityLevel.MEDIUM,
            goal = profile?.goal ?: Constants.Goals.IMPROVE_ENERGY,
        ) ?: NutritionTargetsCalculator.defaultTargets()

        return ResolvedTargets(
            calories = storedCal ?: computed.calories,
            proteinG = storedP ?: computed.proteinG,
            fatG = storedF ?: computed.fatG,
            carbsG = storedC ?: computed.carbsG,
            fromProfile = false,
            usedBodyDefaults = usedBodyDefaults,
            autoFilled = !allStored,
        )
    }

    private fun nutritionTargetsHint(resolved: ResolvedTargets): String = when {
        resolved.fromProfile -> "Ваши цели из профиля"
        resolved.usedBodyDefaults ->
            "Подобрали ориентиры (~${resolved.calories} ккал) — укажите рост и вес в профиле для точности"
        else -> "Рассчитали КБЖУ по росту, весу, активности и цели"
    }

    private fun maybePersistComputedTargets(profile: ProfileDto?, resolved: ResolvedTargets) {
        if (profile == null || !resolved.autoFilled) return
        val needsSave = profile.target_daily_calories == null || profile.target_daily_calories == 0 ||
            profile.target_protein_g == null || profile.target_protein_g == 0f ||
            profile.target_fat_g == null || profile.target_fat_g == 0f ||
            profile.target_carbs_g == null || profile.target_carbs_g == 0f
        if (!needsSave) return
        viewModelScope.launch {
            profileRepository.updateNutritionTargets(
                targetDailyCalories = resolved.calories,
                targetProteinG = resolved.proteinG,
                targetFatG = resolved.fatG,
                targetCarbsG = resolved.carbsG,
            )
        }
    }
}
