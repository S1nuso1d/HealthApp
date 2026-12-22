package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.appMotionEnabled
import com.example.healtapp.core.ui.seasonal.FestiveGarland
import com.example.healtapp.core.ui.seasonal.SeasonalHat
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.data.preferences.SeasonalAppearance
import com.example.healtapp.data.preferences.SeasonalMode
import com.example.healtapp.data.preferences.SeasonalPalette

@Composable
internal fun ProfileSeasonalSelector(
    appearance: SeasonalAppearance,
    onEnabled: (Boolean) -> Unit,
    onHat: (Boolean) -> Unit,
    onGarland: (Boolean) -> Unit,
    onPalette: (SeasonalPalette) -> Unit,
    onMode: (SeasonalMode) -> Unit,
) {
    var previewVisible by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)) {
        SeasonalToggle(
            title = "Праздничные украшения",
            subtitle = "Можно выключить всё сразу. Выбранные настройки сохранятся.",
            checked = appearance.enabled,
            onChecked = onEnabled,
        )
        if (appearance.enabled) {
            SeasonalToggle("Праздничные шапки", null, appearance.hat, onHat)
            SeasonalToggle("Гирлянда", null, appearance.garland, onGarland)
            if (appearance.hat || appearance.garland) {
                Text("Предпросмотр", style = MaterialTheme.typography.titleMedium)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(Dimens.BorderWidth, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Box(Modifier.fillMaxWidth().height(80.dp).padding(horizontal = 12.dp).onGloballyPositioned { coordinates ->
                        val bounds = coordinates.boundsInWindow()
                        previewVisible = bounds.width > 0f && bounds.height > 0f
                    }) {
                        FestiveGarland(
                            appearance = appearance,
                            modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(40.dp),
                            visible = previewVisible,
                        )
                        SeasonalHat(
                            appearance = appearance,
                            modifier = Modifier.align(Alignment.BottomCenter).size(width = 48.dp, height = 32.dp),
                        )
                    }
                }
            }
            if (appearance.garland) {
                Text("Цвет огоньков", style = MaterialTheme.typography.titleMedium)
                Column(modifier = Modifier.selectableGroup()) {
                    SeasonalPalette.entries.forEach { palette ->
                        SeasonalOption(
                            title = palette.title,
                            selected = palette == appearance.palette,
                            onClick = { onPalette(palette) },
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                palette.argbColors.forEach { rgb ->
                                    Box(Modifier.size(12.dp).background(Color(rgb), CircleShape))
                                }
                            }
                        }
                    }
                }
                Text("Режим гирлянды", style = MaterialTheme.typography.titleMedium)
                Column(modifier = Modifier.selectableGroup()) {
                    SeasonalMode.entries.forEach { mode ->
                        SeasonalOption(
                            title = mode.title,
                            subtitle = mode.description,
                            selected = mode == appearance.mode,
                            onClick = { onMode(mode) },
                        )
                    }
                }
                if (!appMotionEnabled() && appearance.mode != SeasonalMode.STEADY) {
                    Text(
                        "Анимации отключены в Android: огоньки светятся без движения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text("Включите гирлянду, чтобы настроить цвет и режим.", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SeasonalToggle(title: String, subtitle: String?, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChecked)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun SeasonalOption(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.MinTouchTarget)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing()
        RadioButton(selected = selected, onClick = null)
    }
}
