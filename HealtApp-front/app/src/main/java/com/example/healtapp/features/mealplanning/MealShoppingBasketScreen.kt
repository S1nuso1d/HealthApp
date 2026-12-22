package com.example.healtapp.features.mealplanning

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.AppScreen
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.features.meal.ui.components.MealSheetHeader

private const val NotEditing = -1L
private const val NewLine = 0L

@Composable
internal fun MealBasketScreen(onBack: () -> Unit) {
    val vm: MealShoppingViewModel = hiltViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editId by rememberSaveable { mutableLongStateOf(NotEditing) }
    var removeId by rememberSaveable { mutableLongStateOf(NotEditing) }
    var shareError by rememberSaveable { mutableStateOf(false) }
    val lines = state.basket?.items.orEmpty()
    val target = lines.firstOrNull { it.id == editId }
    val removeTarget = lines.firstOrNull { it.id == removeId }
    LaunchedEffect(Unit) { vm.reload() }

    AppScreen(scrollable = false, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        MealSheetHeader(title = "Корзина", onDismiss = onBack, trailing = {
            IconButton(
                enabled = lines.isNotEmpty() && !state.busy,
                onClick = { shareError = !shareBasket(context, lines) },
            ) { Icon(Icons.Default.Share, contentDescription = "Поделиться списком покупок") }
        })
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.busy && state.basket == null) CircularProgressIndicator()
            if (state.error != null && editId == NotEditing && removeId == NotEditing) {
                Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = vm::reload, enabled = !state.busy) { Text("Повторить") }
            }
            if (shareError) Text("Нет доступного приложения для отправки списка.", color = MaterialTheme.colorScheme.error)
            if (state.basket != null && lines.isEmpty()) {
                Text("Корзина пуста", style = MaterialTheme.typography.titleMedium)
                Text("Добавьте продукты вручную или перенесите ингредиенты из плана.",
                    style = MaterialTheme.typography.bodyMedium)
            }
            lines.forEach { line ->
                AppCard(animateEnter = false, quiet = true, contentPadding = PaddingValues(start = 12.dp, end = 2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                            Text(line.name, style = MaterialTheme.typography.titleSmall)
                            shoppingMeasure(line.amount, line.unit)?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        IconButton(enabled = !state.busy, onClick = { vm.clearMessages(); editId = line.id }) {
                            Icon(Icons.Default.Edit, contentDescription = "Изменить: ${line.name}")
                        }
                        IconButton(enabled = !state.busy, onClick = { vm.clearMessages(); removeId = line.id }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Удалить: ${line.name}")
                        }
                    }
                }
            }
        }
        AppButton(
            text = "Добавить продукт",
            onClick = { vm.clearMessages(); editId = NewLine },
            enabled = state.basket != null && !state.busy,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (editId == NewLine || target != null) {
        BasketEditDialog(
            target, state.busy, state.error,
            onClose = { editId = NotEditing; vm.clearMessages() },
            onSave = { input -> vm.save(target?.id, input) { editId = NotEditing } },
        )
    }
    removeTarget?.let { line ->
        AlertDialog(
            onDismissRequest = { if (!state.busy) { removeId = NotEditing; vm.clearMessages() } },
            title = { Text("Удалить продукт?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(line.name)
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(enabled = !state.busy, onClick = { vm.remove(line.id) { removeId = NotEditing } }) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(enabled = !state.busy, onClick = { removeId = NotEditing; vm.clearMessages() }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun BasketEditDialog(
    existing: MealBasketLine?, busy: Boolean, error: String?, onClose: () -> Unit, onSave: (MealBasketInput) -> Unit,
) {
    var name by rememberSaveable(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var amount by rememberSaveable(existing?.id) { mutableStateOf(shoppingAmountText(existing?.amount)) }
    var unit by rememberSaveable(existing?.id) { mutableStateOf(existing?.unit.orEmpty()) }
    val parsed = parseShoppingAmount(amount)
    val invalidAmount = parsed?.isNaN() == true
    val invalidName = name.trim().length > MaxShoppingNameLength
    val invalidUnit = unit.trim().length > MaxShoppingUnitLength
    val valid = name.trim().isNotEmpty() && !invalidName && !invalidUnit && !invalidAmount
    AlertDialog(
        onDismissRequest = { if (!busy) onClose() },
        title = { Text(if (existing == null) "Добавить продукт" else "Изменить продукт") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppTextField(name, { name = it }, "Название", enabled = !busy, isError = invalidName)
                AppTextField(amount, { amount = it }, "Количество (необязательно)", enabled = !busy,
                    keyboardType = KeyboardType.Decimal, isError = invalidAmount)
                AppTextField(unit, { unit = it }, "Единица (необязательно)", enabled = !busy, isError = invalidUnit)
                if (invalidName || invalidUnit) Text("Название — до $MaxShoppingNameLength, единица — до $MaxShoppingUnitLength символов.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (invalidAmount) Text("Введите число от 0 до 20 000 000 или оставьте поле пустым.",
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && valid,
                onClick = { onSave(MealBasketInput(name.trim(), parsed, unit.trim().ifBlank { null })) },
            ) { Text(if (busy) "Сохраняем…" else "Сохранить") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onClose) { Text("Отмена") } },
    )
}

private fun shareBasket(context: Context, lines: List<MealBasketLine>): Boolean = runCatching {
    val text = lines.joinToString(separator = "\n", prefix = "Список покупок\n") { line ->
        val measure = shoppingMeasure(line.amount, line.unit)
        if (measure == null) "• ${line.name}" else "• ${line.name} — $measure"
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Поделиться списком"))
}.isSuccess
