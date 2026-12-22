package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.healtapp.data.preferences.ProfileLayoutStyle
import com.example.healtapp.core.ui.theme.Dimens
import androidx.compose.foundation.BorderStroke

@Composable
fun ProfileLayoutPicker(selected: ProfileLayoutStyle, onSelected: (ProfileLayoutStyle) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Дизайн профиля", style = MaterialTheme.typography.titleMedium)
        listOf(ProfileLayoutStyle.HYBRID, ProfileLayoutStyle.MINIMAL, ProfileLayoutStyle.HEALTH_CENTER).forEach { style ->
            val active = selected == style
            OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(Dimens.RadiusM), border = BorderStroke(Dimens.BorderWidth, if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = .35f)), colors = CardDefaults.outlinedCardColors(containerColor = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .35f) else MaterialTheme.colorScheme.surface)) {
                Row(Modifier.fillMaxWidth().selectable(active, role = Role.RadioButton, onClick = { onSelected(style) }).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.width(56.dp).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val heights = when (style) {
                            ProfileLayoutStyle.MINIMAL -> listOf(10, 4, 4, 4, 4)
                            ProfileLayoutStyle.HEALTH_CENTER -> listOf(12, 16, 12, 4)
                            ProfileLayoutStyle.HYBRID -> listOf(10, 12, 8, 4, 4)
                        }
                        heights.forEachIndexed { index, height ->
                            Box(Modifier.fillMaxWidth().height(height.dp).background(if (index == 1) MaterialTheme.colorScheme.primary.copy(alpha = .55f) else MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(3.dp)))
                        }
                    }
                    Column(Modifier.weight(1f)) {
                        Text(style.title, style = MaterialTheme.typography.titleSmall)
                        Text(style.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RadioButton(selected = active, onClick = null)
                }
            }
        }
    }
}
