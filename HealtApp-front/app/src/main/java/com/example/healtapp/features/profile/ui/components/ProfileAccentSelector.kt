package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.theme.deriveAccentPalette
import com.example.healtapp.core.ui.theme.isAppDarkTheme
import com.example.healtapp.data.preferences.AccentAppearance
import com.example.healtapp.data.preferences.AccentMode

private val accentPresets = listOf(
    0xFF167D76L to "Бирюзовый",
    0xFF4F5966L to "Графитовый",
    0xFF8A61BCL to "Лавандовый",
    0xFF3379BAL to "Синий",
    0xFFBC602CL to "Тёплый оранжевый",
    0xFF718245L to "Оливковый",
    0xFFB7567BL to "Розовый",
)

private val AccentMode.label: String
    get() = when (this) {
        AccentMode.CLASSIC -> "Классический"
        AccentMode.UNIFIED -> "Единый акцент"
        AccentMode.MONOCHROME -> "Монохром"
    }

internal fun profileAccentLabel(appearance: AccentAppearance): String =
    if (appearance.mode == AccentMode.UNIFIED) {
        val color = accentPresets.firstOrNull { it.first == appearance.seedArgb }?.second ?: appearance.seedHex
        "Единый акцент · $color"
    } else appearance.mode.label

@Composable
internal fun ProfileAccentSelector(
    appearance: AccentAppearance,
    onMode: (AccentMode) -> Unit,
    onColor: (Long) -> Unit,
    onCustomColor: (Long) -> Unit,
) {
    var showCustomColor by rememberSaveable { mutableStateOf(false) }
    val activeIsPreset = accentPresets.any { it.first == appearance.seedArgb }
    val savedCustom = appearance.customSeedArgb ?: appearance.seedArgb.takeUnless { activeIsPreset }
    val customSelected = !activeIsPreset && savedCustom == appearance.seedArgb

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            AccentMode.entries.forEach { mode ->
                val selected = appearance.mode == mode
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .selectable(selected = selected, role = Role.RadioButton, onClick = {
                            if (!selected) {
                                onMode(mode)
                            }
                        })
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = selected, onClick = null)
                    Column(Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when (mode) {
                                AccentMode.CLASSIC -> "Исходные цвета приложения"
                                AccentMode.UNIFIED -> "Общий акцент выбранного цвета"
                                AccentMode.MONOCHROME ->
                                    "Оттенки серого; предупреждения и категории здоровья остаются различимыми"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }

        AccentPreview(appearance = appearance)
        if (appearance.mode == AccentMode.UNIFIED) {
            Text("Цвета", style = MaterialTheme.typography.titleMedium)
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                accentPresets.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { (argb, label) ->
                            val selected = appearance.seedArgb == argb
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp, if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.weight(1f)
                                    .heightIn(min = 48.dp)
                                    .selectable(selected = selected, role = Role.RadioButton, onClick = {
                                        onColor(argb)
                                    }),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(Modifier.size(18.dp).background(Color(argb), CircleShape))
                                    Text(label, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (customSelected) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surface,
                                contentColor = if (customSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp, if (customSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    .clickable(role = Role.Button, onClickLabel = "Открыть палитру") {
                                        showCustomColor = true
                                    }
                                    .semantics {
                                        if (customSelected) stateDescription = "Свой цвет выбран"
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Filled.Add,
                                        contentDescription = if (savedCustom != null) "Изменить свой цвет" else "Добавить свой цвет",
                                        modifier = Modifier.size(20.dp),
                                    )
                                    if (savedCustom != null) {
                                        Box(Modifier.size(12.dp).background(Color(savedCustom), CircleShape))
                                        Text(appearance.copy(seedArgb = savedCustom).seedHex, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

        }
    }
    if (showCustomColor && appearance.mode == AccentMode.UNIFIED) {
        ProfileCustomColorDialog(
            appearance = appearance.copy(seedArgb = savedCustom ?: appearance.seedArgb),
            onDismiss = { showCustomColor = false },
            onApply = { seed ->
                showCustomColor = false
                onCustomColor(seed)
            },
        )
    }
}

@Composable
internal fun AccentPreview(appearance: AccentAppearance, draft: Long? = null) {
    val scheme = MaterialTheme.colorScheme
    val mode = appearance.mode
    val seed = when (mode) {
        AccentMode.CLASSIC -> null
        AccentMode.UNIFIED -> draft ?: appearance.seedArgb
        AccentMode.MONOCHROME -> AccentAppearance().seedArgb
    }
    val dark = isAppDarkTheme()
    val palette = remember(seed, dark, mode) {
        seed?.let { deriveAccentPalette(it, dark, monochrome = mode == AccentMode.MONOCHROME) }
    }
    val start = palette?.let { Color(it.heroStart) } ?: scheme.primary
    val end = palette?.let { Color(it.heroEnd) } ?: start
    val onHero = palette?.let { Color(it.onHero) } ?: scheme.onPrimary
    val container = palette?.let { Color(it.container) } ?: scheme.primaryContainer
    val onContainer = palette?.let { Color(it.onContainer) } ?: scheme.onPrimaryContainer

    Surface(shape = MaterialTheme.shapes.medium, color = container, contentColor = onContainer) {
        Column(Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(start, end))).padding(14.dp),
            ) {
                Text("Предпросмотр", color = onHero, style = MaterialTheme.typography.titleMedium)
                Text(
                    if (draft != null && mode == AccentMode.UNIFIED) "Свой цвет · не применён"
                    else profileAccentLabel(appearance),
                    color = onHero,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text("Пример акцентной карточки", Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
