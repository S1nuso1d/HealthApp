package com.example.healtapp.features.receptoria

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.AppRefreshBus
import com.example.healtapp.data.network.api.IntegrationsApi
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import retrofit2.HttpException
import java.time.OffsetDateTime
import java.util.UUID

data class ReceptoriaUiState(
    val status: RecipeLinkStatus? = null,
    val recipe: RecipeCard? = null,
    val preview: RecipePreview? = null,
    val busy: Boolean = false,
    val error: String? = null,
    val result: String? = null,
    val pendingImport: Boolean = false,
    val imported: Boolean = false,
)

@HiltViewModel
class ReceptoriaViewModel @Inject constructor(
    private val api: IntegrationsApi,
    private val saved: SavedStateHandle,
) : ViewModel() {
    private val routeId = saved.get<String>("recipeId")
    private val _state = MutableStateFlow(ReceptoriaUiState(
        pendingImport = saved.get<String>("m04_key") != null && saved.get<String>("m04_recipe_id") == routeId && routeId != null
    ))
    val state = _state.asStateFlow()

    fun status() = operation {
        val status = api.receptoriaStatus()
        _state.update { it.copy(status = status) }
    }

    fun begin(open: (String) -> Unit) = operation {
        val link = api.receptoriaStart()
        val url = java.net.URI(link.telegram_url)
        if (url.scheme != "https" || url.host != "t.me" || url.rawUserInfo != null ||
            url.port !in listOf(-1,443) || url.rawFragment != null ||
            !Regex("/[A-Za-z0-9_]{5,32}").matches(url.rawPath) ||
            !Regex("start=link_[A-Za-z0-9_-]{22,58}").matches(url.rawQuery ?: "")) {
            error("Invalid link")
        }
        open(link.telegram_url)
        _state.update { it.copy(result = "Подтвердите связь в Telegram; затем вернитесь сюда.") }
    }

    fun revoke() = operation {
        val status = api.receptoriaRevoke()
        _state.update { it.copy(status = status, result = "Связь отключена.") }
    }

    fun load(id: String) = operation {
        _state.update { it.copy(recipe = null, preview = null) }
        if (!validRecipeId(id) || routeId != id) error("Invalid id")
        val recipe = api.receptoriaRecipe(id)
        if (recipe.recipe_id != id) error("Unexpected recipe")
        _state.update { it.copy(recipe = recipe, preview = null) }
    }

    fun invalidatePreview() {
        if (!_state.value.pendingImport) _state.update { it.copy(preview = null) }
    }

    fun preview(id: String, count: String) = operation {
        if (routeId != id || _state.value.pendingImport) return@operation
        val recipe = _state.value.recipe?.takeIf { it.recipe_id == id } ?: return@operation
        val portions = parseRecipeServings(count) ?: return@operation
        _state.update { it.copy(preview = null) }
        val preview = api.receptoriaPreview(id, RecipePortion(recipe.version, portions))
        if (preview.recipe_id != id || preview.version != recipe.version || preview.servings != portions) error("Unexpected preview")
        _state.update { it.copy(preview = preview, imported = false) }
    }

    fun import(id: String, meal: String) {
        if (_state.value.busy || _state.value.imported || routeId != id) return
        val previous = pendingBody(id)
        if (_state.value.pendingImport && previous == null) return
        val preview = _state.value.preview?.takeIf {
            it.recipe_id == id && _state.value.recipe?.recipe_id == id &&
                it.version == _state.value.recipe?.version
        }
        val body = previous ?: preview?.takeIf { it.import_enabled }?.let {
            RecipeImport(it.version, it.servings, meal, OffsetDateTime.now().toString())
        } ?: return
        val key = saved.get<String>("m04_key") ?: UUID.randomUUID().toString()
        saved["m04_key"] = key
        saved["m04_recipe_id"] = id
        saved["m04_version"] = body.version
        saved["m04_servings"] = body.servings
        saved["m04_meal"] = body.meal_type
        saved["m04_time"] = body.meal_time
        _state.update { it.copy(pendingImport = true) }
        operation {
            try {
                api.receptoriaImport(id, key, body)
                clearPending()
                AppRefreshBus.notifyDataChanged()
                _state.update { it.copy(pendingImport = false, imported = true, result = "Порция добавлена в дневник.") }
            } catch (e: HttpException) {
                if (e.code() in listOf(400, 404, 409, 422)) {
                    clearPending()
                    _state.update { it.copy(pendingImport = false, preview = null) }
                }
                throw e
            }
        }
    }

    private fun pendingBody(id: String): RecipeImport? {
        if (saved.get<String>("m04_recipe_id") != id) return null
        return RecipeImport(saved.get<String>("m04_version") ?: return null,
            saved.get<Double>("m04_servings") ?: return null,
            saved.get<String>("m04_meal") ?: return null,
            saved.get<String>("m04_time") ?: return null)
    }

    private fun clearPending() {
        listOf("m04_key","m04_recipe_id","m04_version","m04_servings","m04_meal","m04_time").forEach { saved.remove<Any>(it) }
    }

    private fun operation(block: suspend () -> Unit) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val text = when ((e as? HttpException)?.code()) {
                    401 -> "Сессия истекла. Войдите снова."
                    404 -> "Рецепт недоступен. Проверьте связь аккаунтов."
                    409 -> "Рецепт изменился или связь конфликтует. Откройте заново."
                    422 -> "Проверьте параметры порции и время."
                    else -> "Receptoria временно недоступна. Повторите позже."
                }
                _state.update { it.copy(error = text) }
            } finally {
                _state.update { it.copy(busy = false) }
            }
        }
    }
}
