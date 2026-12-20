package com.example.healtapp.features.social.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.components.AppButton
import com.example.healtapp.core.ui.components.AppCard
import com.example.healtapp.core.ui.components.EmptyStateCard
import com.example.healtapp.core.ui.components.SectionHeader
import com.example.healtapp.data.network.dto.social.ClubMemberResponseDto
import com.example.healtapp.data.network.dto.social.ClubRestrictionDto
import com.example.healtapp.data.network.dto.social.ClubResponseDto
import com.example.healtapp.features.social.presentation.ClubDetailUiState

@Composable
fun ClubManagementPanel(
    club: ClubResponseDto,
    state: ClubDetailUiState,
    onRefresh: () -> Unit,
    onSetRole: (Int, String) -> Unit,
    onRemoveMember: (Int) -> Unit,
    onApproveRequest: (Int) -> Unit,
    onRejectRequest: (Int) -> Unit,
    onApplyRestriction: (Int, String, String) -> Unit,
    onRevokeRestriction: (ClubRestrictionDto) -> Unit,
    onReviewReport: (Int, String) -> Unit,
    onTransferOwnership: (Int) -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var transferTarget by remember { mutableStateOf<ClubMemberResponseDto?>(null) }
    var restrictionTarget by remember { mutableStateOf<Pair<ClubMemberResponseDto, String>?>(null) }
    var restrictionReason by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionHeader(
            title = "Центр управления",
            subtitle = "Участники, заявки, модерация и журнал действий",
        )
        AppButton(text = "Обновить данные", onClick = onRefresh, isSecondary = true)

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Участники", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Поиск участников") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                val visibleMembers = state.members.filter {
                    search.isBlank() || it.user.display_name.contains(search, ignoreCase = true)
                }
                if (visibleMembers.isEmpty()) {
                    EmptyStateCard(title = "Участники не найдены", text = "Измените поисковый запрос")
                } else {
                    visibleMembers.forEach { member ->
                        ManagementMemberRow(
                            member = member,
                            actorRole = state.myRole,
                            onSetRole = { role -> onSetRole(member.user.user_id, role) },
                            onRemove = { onRemoveMember(member.user.user_id) },
                            onRestriction = { type ->
                                restrictionReason = ""
                                restrictionTarget = member to type
                            },
                            onTransfer = { transferTarget = member },
                        )
                    }
                }
            }
        }

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Заявки на вступление", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (state.joinRequests.isEmpty()) {
                    Text("Новых заявок нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.joinRequests.forEach { request ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(request.user.display_name, modifier = Modifier.weight(1f))
                            TextButton(onClick = { onApproveRequest(request.id) }) { Text("Принять") }
                            TextButton(onClick = { onRejectRequest(request.id) }) { Text("Отклонить") }
                        }
                    }
                }
            }
        }

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Жалобы", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (state.reports.isEmpty()) {
                    Text("Открытых жалоб нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.reports.forEach { report ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(report.reason, fontWeight = FontWeight.SemiBold)
                                Text("${report.target_type} #${report.target_id}", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(onClick = { onReviewReport(report.id, "actioned") }) { Text("Решено") }
                            TextButton(onClick = { onReviewReport(report.id, "dismissed") }) { Text("Отклонить") }
                        }
                    }
                }
            }
        }

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Ограничения", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (state.restrictions.isEmpty()) {
                    Text("Действующих ограничений нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.restrictions.filter { it.revoked_at == null }.forEach { restriction ->
                        RestrictionRow(restriction = restriction, onRevoke = { onRevokeRestriction(restriction) })
                    }
                }
            }
        }

        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Журнал действий", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                state.auditLog.take(20).forEach { entry ->
                    Text(
                        text = "${entry.action} · ${entry.target_type ?: "сообщество"} ${entry.target_id ?: ""}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    entry.reason?.takeIf { it.isNotBlank() }?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (state.auditLog.isEmpty()) Text("Действий пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    transferTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { transferTarget = null },
            title = { Text("Передать владение?") },
            text = { Text("Владельцем станет ${target.user.display_name}. Вернуть владение можно будет только новой передачей.") },
            confirmButton = {
                TextButton(onClick = { onTransferOwnership(target.user.user_id); transferTarget = null }) { Text("Передать") }
            },
            dismissButton = { TextButton(onClick = { transferTarget = null }) { Text("Отмена") } },
        )
    }

    restrictionTarget?.let { (target, type) ->
        AlertDialog(
            onDismissRequest = { restrictionTarget = null },
            title = { Text(if (type == "ban") "Заблокировать участника?" else "Ограничить участника?") },
            text = {
                OutlinedTextField(
                    value = restrictionReason,
                    onValueChange = { restrictionReason = it },
                    label = { Text("Причина") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = restrictionReason.isNotBlank(),
                    onClick = {
                        onApplyRestriction(target.user.user_id, type, restrictionReason.trim())
                        restrictionTarget = null
                    },
                ) { Text("Подтвердить") }
            },
            dismissButton = { TextButton(onClick = { restrictionTarget = null }) { Text("Отмена") } },
        )
    }
}

@Composable
private fun ManagementMemberRow(
    member: ClubMemberResponseDto,
    actorRole: String?,
    onSetRole: (String) -> Unit,
    onRemove: () -> Unit,
    onRestriction: (String) -> Unit,
    onTransfer: () -> Unit,
) {
    val levels = mapOf("member" to 0, "moderator" to 1, "admin" to 2, "owner" to 3)
    val canManage = (levels[actorRole] ?: -1) > (levels[member.role] ?: 0) && !member.user.is_self
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(member.user.display_name, fontWeight = FontWeight.SemiBold)
                Text(member.role, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (canManage) {
                TextButton(onClick = { onSetRole(if (member.role == "member") "moderator" else "member") }) {
                    Text(if (member.role == "member") "Модератор" else "Снять роль")
                }
            }
        }
        if (canManage) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onRestriction("mute") }) { Text("Mute") }
                TextButton(onClick = { onRestriction("ban") }) { Text("Ban") }
                TextButton(onClick = onRemove) { Text("Исключить") }
                if (actorRole == "owner") TextButton(onClick = onTransfer) { Text("Владелец") }
            }
        }
    }
}

@Composable
private fun RestrictionRow(restriction: ClubRestrictionDto, onRevoke: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(modifier = Modifier.weight(1f)) {
            Text("${restriction.restriction_type} · участник #${restriction.user_id}", fontWeight = FontWeight.SemiBold)
            Text(restriction.reason, style = MaterialTheme.typography.bodySmall)
            restriction.ends_at?.let { Text("До $it", style = MaterialTheme.typography.labelSmall) }
        }
        TextButton(onClick = onRevoke) { Text("Снять") }
    }
}
