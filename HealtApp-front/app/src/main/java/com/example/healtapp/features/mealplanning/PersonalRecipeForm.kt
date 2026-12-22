package com.example.healtapp.features.mealplanning

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.components.FeatureInlineNotice
import coil.compose.AsyncImage
import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class PersonalRecipeRequest(
    val title: String,
    val description: String?,
    val servings: Double,
    @SerializedName("meal_categories") val mealCategories: List<String>,
    val ingredients: List<PlanningIngredient>,
    val steps: List<PlanningStep>,
)

internal data class RecipeIngredientInput(val name: String = "", val amount: String = "", val unit: String = "") : Serializable
internal data class RecipeStepInput(val text: String = "", val minutes: String = "", val preservedSeconds: Int? = null) : Serializable

private val recipeCategories = linkedMapOf(
    "breakfast" to "Завтрак",
    "lunch" to "Обед",
    "dinner" to "Ужин",
    "snack" to "Перекус",
)

private fun recipeNumber(raw: String, maximum: Double): Double? =
    raw.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 && it <= maximum }

internal fun buildPersonalRecipe(
    title: String,
    description: String,
    servings: String,
    categories: List<String>,
    ingredients: List<RecipeIngredientInput>,
    steps: List<RecipeStepInput>,
): Pair<PersonalRecipeRequest?, String?> {
    if (title.trim().length !in 1..120) return null to "Введите название рецепта."
    val portions = recipeNumber(servings, 20.0) ?: return null to "Укажите число порций больше 0 и не больше 20."
    if (categories.isEmpty() || categories.any { it !in recipeCategories }) return null to "Выберите хотя бы один приём пищи."
    if (ingredients.size !in 1..50) return null to "Добавьте от 1 до 50 ингредиентов."
    val preparedIngredients = ingredients.mapIndexed { i, row ->
        val amount = recipeNumber(row.amount, 1_000_000.0)
        if (row.name.trim().length !in 1..120 || row.unit.trim().length > 24 ||
            (row.amount.isNotBlank() && amount == null)
        ) {
            return null to "Проверьте название и указанное количество ингредиента №${i + 1}."
        }
        PlanningIngredient(row.name.trim(), amount, row.unit.trim().ifBlank { null })
    }
    if (steps.size > 30) return null to "Можно добавить не больше 30 шагов."
    val preparedSteps = steps.mapIndexed { i, row ->
        val minutes = row.minutes.trim().takeIf(String::isNotEmpty)?.toIntOrNull()?.takeIf { it in 1..1440 }
        if (row.text.trim().length !in 1..800) return null to "Добавьте описание шага №${i + 1}."
        if (row.minutes.isNotBlank() && minutes == null) return null to "Время шага №${i + 1}: от 1 до 1440 минут."
        PlanningStep(row.text.trim(), minutes?.times(60) ?: row.preservedSeconds?.takeIf { it in 1..86400 })
    }
    return PersonalRecipeRequest(
        title.trim(), description.trim().takeIf(String::isNotEmpty), portions,
        recipeCategories.keys.filter { it in categories }, preparedIngredients, preparedSteps,
    ) to null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PersonalRecipeForm(
    onBack: () -> Unit,
    saving: Boolean,
    error: String?,
    parsed: ParsedPersonalRecipe?,
    parsing: Boolean,
    parseError: String?,
    savedRecipe: PlanningRecipe?,
    onParse: (String) -> Unit,
    onSubmit: (PersonalRecipeRequest, Uri?) -> Unit,
    onRetryPhoto: (Uri) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var servings by rememberSaveable { mutableStateOf("") }
    var categories by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var ingredients by rememberSaveable { mutableStateOf(arrayListOf(RecipeIngredientInput())) }
    var steps by rememberSaveable { mutableStateOf(arrayListOf<RecipeStepInput>()) }
    var validation by rememberSaveable { mutableStateOf<String?>(null) }

    var editing by rememberSaveable { mutableStateOf(false) }
    var imported by rememberSaveable { mutableStateOf(false) }
    var rawText by rememberSaveable { mutableStateOf("") }
    var photo by rememberSaveable { mutableStateOf<Uri?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photo = uri
    }
    val pickPhoto = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    LaunchedEffect(parsed) {
        if (parsed != null && !imported) {
            title = parsed.title.orEmpty()
            description = parsed.description.orEmpty()
            servings = personalRecipeNumberText(parsed.servings)
            categories = ArrayList(parsed.mealCategories.filter { it in recipeCategories })
            ingredients = ArrayList(parsed.ingredients.map {
                RecipeIngredientInput(it.name, personalRecipeNumberText(it.amount), it.unit.orEmpty())
            }.ifEmpty { listOf(RecipeIngredientInput()) })
            steps = ArrayList(parsed.steps.map {
                val seconds = it.timerSeconds
                RecipeStepInput(
                    text = it.text,
                    minutes = seconds?.takeIf { value -> value % 60 == 0 }?.div(60)?.toString().orEmpty(),
                    preservedSeconds = seconds?.takeUnless { value -> value % 60 == 0 },
                )
            })
            imported = true
            editing = true
        }
    }

    fun edit(block: () -> Unit) {
        if (saving || savedRecipe != null) return
        validation = null
        block()
    }
    val goBack = { if (!saving) onBack() }
    BackHandler(onBack = goBack)
    if (savedRecipe != null) {
        AppScreen(title = "Фото рецепта", onNavigateBack = goBack, scrollStateKey = "personal_recipe_photo") {
            Text("Рецепт «${savedRecipe.title}» уже сохранён.", style = MaterialTheme.typography.titleMedium)
            if (saving) {
                Text("Загружаем фото…")
                CircularProgressIndicator()
            } else {
                error?.let { FeatureInlineNotice(text = it, isError = true) }
                RecipePhotoInput(photo, pickPhoto, { photo = null }, enabled = true)
                AppButton("Повторить загрузку фото", { photo?.let(onRetryPhoto) }, enabled = photo != null)
                AppButton("Вернуться к рецептам", goBack, isSecondary = true)
            }
        }
        return
    }

    if (!editing) {
        AppScreen(title = "Свой рецепт", onNavigateBack = goBack, scrollStateKey = "personal_recipe_prompt") {
            AppCard(animateEnter = false) {
                Text("Вставьте рецепт целиком", style = MaterialTheme.typography.titleMedium)
                Text(
                    "По кнопке на сервер отправится только этот текст. ИИ заполнит черновик, который можно проверить и изменить.",
                    style = MaterialTheme.typography.bodySmall,
                )
                AppTextField(
                    rawText, { rawText = it.take(6_000) }, "Название, ингредиенты и шаги",
                    enabled = !parsing, singleLine = false, maxLines = 12,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 144.dp),
                )
                Text("${rawText.length} / 6 000", style = MaterialTheme.typography.bodySmall)
                parseError?.let { FeatureInlineNotice(text = it, isError = true) }
                if (parsing) CircularProgressIndicator()
                AppButton(
                    if (parsing) "Разбираем рецепт…" else "Разобрать с ИИ",
                    { onParse(rawText) },
                    enabled = !parsing && rawText.isNotBlank(),
                )
                AppButton("Заполнить вручную", { editing = true }, enabled = !parsing, isSecondary = true)
            }
        }
        return
    }

    AppScreen(title = "Свой рецепт", onNavigateBack = goBack, scrollStateKey = "personal_recipe_create") {
        if (imported) {
            FeatureInlineNotice(text = "Проверьте черновик. Неизвестные порции и количества не были додуманы.")
            parsed?.warnings.orEmpty().take(6).forEach { warning ->
                if (warning.isNotBlank()) Text(warning, style = MaterialTheme.typography.bodySmall)
            }
        }
        RecipePhotoInput(photo, pickPhoto, { photo = null }, enabled = !saving)
        AppCard(animateEnter = false) {
            AppTextField(title, { edit { title = it.take(120) } }, "Название", enabled = !saving)
            AppTextField(
                description, { edit { description = it.take(400) } }, "Описание (необязательно)",
                enabled = !saving, singleLine = false, maxLines = 4,
            )
            AppTextField(servings, { edit { servings = it.take(8) } }, "Порции", enabled = !saving, keyboardType = KeyboardType.Decimal)
            Text("Приёмы пищи", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recipeCategories.forEach { (id, label) ->
                    FilterChip(
                        selected = id in categories,
                        onClick = { edit { categories = ArrayList(if (id in categories) categories - id else categories + id) } },
                        enabled = !saving,
                        label = { Text(label) },
                    )
                }
            }
        }

        Text("Ингредиенты", style = MaterialTheme.typography.titleMedium)
        Text("Неизвестное количество или единицу можно не указывать.", style = MaterialTheme.typography.bodySmall)
        ingredients.forEachIndexed { index, row ->
            AppCard(animateEnter = false, quiet = true) {
                RecipeFormRowTitle("Ингредиент ${index + 1}", !saving && ingredients.size > 1) {
                    edit { ingredients = ArrayList(ingredients.filterIndexed { at, _ -> at != index }) }
                }
                fun update(value: RecipeIngredientInput) { edit { ingredients = ArrayList(ingredients).apply { set(index, value) } } }
                AppTextField(row.name, { update(row.copy(name = it.take(120))) }, "Название", enabled = !saving)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppTextField(
                        row.amount, { update(row.copy(amount = it.take(14))) }, "Количество",
                        enabled = !saving, keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f),
                    )
                    AppTextField(row.unit, { update(row.copy(unit = it.take(24))) }, "Единица", enabled = !saving, modifier = Modifier.weight(1f))
                }
            }
        }
        AppButton("Добавить ингредиент", { edit { ingredients = ArrayList(ingredients + RecipeIngredientInput()) } },
            enabled = !saving && ingredients.size < 50, isSecondary = true)

        Text("Шаги приготовления", style = MaterialTheme.typography.titleMedium)
        steps.forEachIndexed { index, row ->
            AppCard(animateEnter = false, quiet = true) {
                RecipeFormRowTitle("Шаг ${index + 1}", !saving) {
                    edit { steps = ArrayList(steps.filterIndexed { at, _ -> at != index }) }
                }
                fun update(value: RecipeStepInput) { edit { steps = ArrayList(steps).apply { set(index, value) } } }
                AppTextField(
                    row.text, { update(row.copy(text = it.take(800))) }, "Что сделать",
                    enabled = !saving, singleLine = false, maxLines = 6,
                )
                AppTextField(
                    row.minutes, { update(row.copy(minutes = it.take(4), preservedSeconds = null)) }, "Минуты (необязательно)",
                    placeholder = row.preservedSeconds?.let { "Сохранится $it сек." },
                    enabled = !saving, keyboardType = KeyboardType.Number,
                )
            }
        }
        AppButton("Добавить шаг", { edit { steps = ArrayList(steps + RecipeStepInput()) } },
            enabled = !saving && steps.size < 30, isSecondary = true)

        (validation ?: error)?.let { FeatureInlineNotice(text = it, isError = true) }
        AppButton(
            text = if (saving) "Сохраняем…" else "Сохранить рецепт",
            enabled = !saving,
            onClick = {
                val (request, problem) = buildPersonalRecipe(title, description, servings, categories, ingredients, steps)
                validation = problem
                if (request != null) onSubmit(request, photo)
            },
        )
    }
}

internal fun personalRecipeNumberText(value: Double?): String =
    value?.takeIf { it.isFinite() && it > 0 }?.let {
        java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString().replace('.', ',')
    }.orEmpty()

@Composable
private fun RecipePhotoInput(photo: Uri?, onChoose: () -> Unit, onRemove: () -> Unit, enabled: Boolean) {
    AppCard(animateEnter = false, quiet = true) {
        Text("Фото (необязательно)", style = MaterialTheme.typography.titleMedium)
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = "Выбранное фото рецепта",
                modifier = Modifier.fillMaxWidth().height(135.dp).clip(MaterialTheme.shapes.medium),
                contentScale = ContentScale.Crop,
            )
        }
        AppButton(if (photo == null) "Выбрать фото" else "Заменить фото", onChoose, enabled = enabled, isSecondary = true)
        if (photo != null) AppButton("Убрать фото", onRemove, enabled = enabled, isSecondary = true)
    }
}

@Composable
private fun RecipeFormRowTitle(title: String, canRemove: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        IconButton(onClick = onRemove, enabled = canRemove) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Удалить: $title")
        }
    }
}
