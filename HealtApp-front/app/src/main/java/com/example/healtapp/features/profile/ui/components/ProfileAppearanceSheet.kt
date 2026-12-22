package com.example.healtapp.features.profile.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.animation.AppAnimations
import com.example.healtapp.core.ui.animation.AppMotion
import com.example.healtapp.core.ui.animation.appMotionEnabled
import com.example.healtapp.core.ui.theme.Dimens

private enum class AppearanceSection(val title: String, val icon: ImageVector) {
    BASIC("Основное", Icons.Filled.Tune),
    COLORS("Цветовой режим", Icons.Filled.Palette),
    FESTIVE("Праздничное оформление", Icons.Filled.AutoAwesome),
}

@Composable
internal fun ProfileAppearanceSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    basic: @Composable () -> Unit,
    colors: @Composable () -> Unit,
    festive: @Composable () -> Unit,
) {
    if (!visible) return
    // Intentionally tied to this sheet opening, not persisted with the settings.
    var section by remember { mutableStateOf<AppearanceSection?>(null) }
    val sections = rememberSaveableStateHolder()
    val motion = appMotionEnabled()

    ProfileFormSheet(
        visible = true,
        title = "Оформление",
        onDismiss = onDismiss,
        limitHeight = true,
        animateDismiss = true,
    ) {
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        val scheme = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AppearanceSection.entries.forEach { option ->
                val expanded = section == option
                val rotation by animateFloatAsState(
                    targetValue = if (expanded) 180f else 0f,
                    animationSpec = if (motion) AppMotion.tweenShort() else snap(),
                    label = "appearanceChevron",
                )
                Column {
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(Dimens.RadiusM),
                        border = BorderStroke(
                            Dimens.BorderWidth,
                            if (expanded) scheme.primary else scheme.outline.copy(alpha = 0.35f),
                        ),
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (expanded) scheme.primaryContainer.copy(alpha = 0.35f) else scheme.surface,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = if (expanded) "Свернуть" else "Развернуть",
                                ) {
                                    focus.clearFocus()
                                    keyboard?.hide()
                                    section = if (expanded) null else option
                                }
                                .semantics {
                                    stateDescription = if (expanded) "Развёрнуто" else "Свёрнуто"
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = scheme.primaryContainer,
                                contentColor = scheme.onPrimaryContainer,
                            ) {
                                Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                                    Icon(option.icon, contentDescription = null, modifier = Modifier.size(19.dp))
                                }
                            }
                            Text(
                                text = option.title,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Icon(
                                Icons.Filled.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.rotate(rotation),
                                tint = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = expanded,
                        enter = if (motion) AppAnimations.expandFadeEnter() else EnterTransition.None,
                        // Switching removes old controls immediately; only the tapped group expands.
                        exit = if (motion && section == null) AppAnimations.shrinkFadeExit() else ExitTransition.None,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            sections.SaveableStateProvider(option.name) {
                                when (option) {
                                    AppearanceSection.BASIC -> basic()
                                    AppearanceSection.COLORS -> colors()
                                    AppearanceSection.FESTIVE -> festive()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
