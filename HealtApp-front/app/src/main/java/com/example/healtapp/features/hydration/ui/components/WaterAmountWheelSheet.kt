package com.example.healtapp.features.hydration.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.flow.collect
import kotlin.math.abs
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppTextField
import com.example.healtapp.core.ui.theme.chipSelectedColor
import com.example.healtapp.core.ui.theme.themedCardBlue
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WaterAmountWheelSheet(
    visible: Boolean,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    if (!visible) return
    val busy by rememberUpdatedState(saving)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !busy || it != androidx.compose.material3.SheetValue.Hidden },
    )
    val values = remember { (50..2000 step 25).toList() }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = values.indexOf(250))
    val scope = rememberCoroutineScope()
    var manual by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val centeredIndex by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - center) }?.index
                ?: listState.firstVisibleItemIndex
        }
    }
    val amount = if (manual) input.toIntOrNull()?.takeIf { it in 50..2000 } else values[centeredIndex]
    val moving = !manual && listState.isScrollInProgress
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(listState, manual) {
        var previous = centeredIndex
        snapshotFlow { centeredIndex }.collect { index ->
            if (!manual && index != previous && listState.isScrollInProgress) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            previous = index
        }
    }

    fun select(index: Int) {
        manual = false
        scope.launch { listState.animateScrollToItem(index) }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Добавить воду", style = MaterialTheme.typography.headlineSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(100, 200, 250, 500).forEach { preset ->
                    FilterChip(
                        selected = amount == preset,
                        enabled = !saving,
                        onClick = { select(values.indexOf(preset)) },
                        label = { Text("$preset мл") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipSelectedColor(themedCardBlue()),
                        ),
                    )
                }
            }
            if (manual) {
                AppTextField(
                    value = input,
                    onValueChange = { if (it.all(Char::isDigit)) input = it },
                    label = "Свой объём, мл (50–2 000)",
                    keyboardType = KeyboardType.Number,
                    enabled = !saving,
                )
            } else {
                val rowHeight = 48.dp
                LazyColumn(
                    state = listState,
                    userScrollEnabled = !saving,
                    flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
                    modifier = Modifier.fillMaxWidth().height(rowHeight * 5),
                    contentPadding = PaddingValues(vertical = rowHeight * 2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(values) { index, value ->
                        val selected = index == centeredIndex
                        val emphasis by remember(index, listState) {
                            derivedStateOf {
                                val layout = listState.layoutInfo
                                val center = (layout.viewportStartOffset + layout.viewportEndOffset) / 2f
                                val item = layout.visibleItemsInfo.firstOrNull { it.index == index }
                                if (item == null || item.size == 0) 0f else
                                    (1f - abs(item.offset + item.size / 2f - center) / (item.size * 2f)).coerceIn(0f, 1f)
                            }
                        }
                        TextButton(
                            onClick = { select(index) },
                            enabled = !saving,
                            modifier = Modifier.fillMaxWidth().height(rowHeight),
                            contentPadding = PaddingValues(0.dp),
                        ) {
                            Text(
                                if (selected) "$value мл" else value.toString(),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = 0.88f + emphasis * 0.34f
                                    scaleY = scaleX
                                    alpha = 0.45f + emphasis * 0.55f
                                },
                                color = lerp(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.primary, emphasis),
                            )
                        }
                    }
                }
            }
            TextButton(
                enabled = !saving && !moving,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                onClick = {
                    if (manual) {
                        select(amount?.let { values.indexOf(it) }?.takeIf { it >= 0 } ?: centeredIndex)
                    } else {
                        input = values[centeredIndex].toString()
                        manual = true
                    }
                },
            ) { Text(if (manual) "Выбрать на колесе" else "Ввести вручную") }
            if (amount == null || error != null) {
                Text(
                    if (amount == null) "Введите от 50 до 2 000 мл." else error.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), enabled = !saving) {
                    Text("Отменить")
                }
                Button(
                    onClick = { amount?.let(onConfirm) },
                    modifier = Modifier.weight(1.5f),
                    enabled = !saving && !moving && amount != null,
                ) {
                    Text(when {
                        saving -> "Сохраняем…"
                        amount == null -> "Добавить"
                        else -> "Добавить $amount мл"
                    })
                }
            }
        }
    }
}
