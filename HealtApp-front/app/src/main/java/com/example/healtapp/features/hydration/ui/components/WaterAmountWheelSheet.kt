package com.example.healtapp.features.hydration.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WaterAmountWheelSheet(
    visible: Boolean,
    presets: List<Int> = listOf(100, 200, 250, 500),
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val values = remember { (50..1000 step 50).toList() }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var manualValue by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }
    val centeredIndex by remember {
        derivedStateOf { (listState.firstVisibleItemIndex + 2).coerceIn(0, values.lastIndex) }
    }
    val selectedValue = manualValue.toIntOrNull()?.takeIf { it > 0 } ?: values[centeredIndex]

    LaunchedEffect(Unit) {
        listState.scrollToItem(values.indexOf(250).coerceAtLeast(0))
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Добавить воду", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Выберите объём в центре колеса или введите своё значение.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = selectedValue == preset && manualValue.isBlank(),
                        onClick = {
                            manualValue = ""
                            scope.launch { listState.animateScrollToItem(values.indexOf(preset).coerceAtLeast(0)) }
                        },
                        label = { Text("$preset мл") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = chipSelectedColor(themedCardBlue()),
                        ),
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(220.dp),
                contentAlignment = Alignment.Center,
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 82.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    itemsIndexed(values) { index, value ->
                        TextButton(
                            onClick = {
                                manualValue = ""
                                scope.launch { listState.animateScrollToItem(index) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "$value мл",
                                style = if (index == centeredIndex) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.bodyLarge,
                                color = if (index == centeredIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            AppTextField(
                value = manualValue,
                onValueChange = { manualValue = it.filter(Char::isDigit).take(4) },
                label = "Свой объём, мл",
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), enabled = !isSubmitting) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        if (isSubmitting) return@Button
                        isSubmitting = true
                        onConfirm(selectedValue.coerceIn(50, 2000))
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f),
                    enabled = !isSubmitting,
                ) { Text("Добавить $selectedValue мл") }
            }
        }
    }
}
