package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp

private enum class AppearanceSection(val title: String) {
    BASIC("Основное"),
    COLORS("Цветовой режим"),
    FESTIVE("Праздничное оформление"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileAppearanceSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    basic: @Composable () -> Unit,
    colors: @Composable () -> Unit,
    festive: @Composable () -> Unit,
) {
    if (!visible) return
    var section by rememberSaveable { mutableStateOf(AppearanceSection.BASIC) }
    val sections = rememberSaveableStateHolder()
    val scroll = rememberScrollState()

    ProfileFormSheet(
        visible = true,
        title = "Оформление",
        subtitle = "Настройки внешнего вида приложения",
        onDismiss = onDismiss,
        limitHeight = true,
        scrollState = scroll,
    ) {
        val focus = LocalFocusManager.current
        var resetScroll by rememberSaveable { mutableStateOf(false) }
        LaunchedEffect(section, resetScroll) {
            if (resetScroll) {
                scroll.scrollTo(0)
                resetScroll = false
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppearanceSection.entries.forEach { option ->
                FilterChip(
                    selected = section == option,
                    onClick = {
                        if (section != option) {
                            focus.clearFocus()
                            section = option
                            resetScroll = true
                        }
                    },
                    label = { Text(option.title) },
                    modifier = Modifier.heightIn(min = 48.dp),
                )
            }
        }
        HorizontalDivider()
        sections.SaveableStateProvider(section.name) {
            when (section) {
                AppearanceSection.BASIC -> basic()
                AppearanceSection.COLORS -> colors()
                AppearanceSection.FESTIVE -> festive()
            }
        }
    }
}
