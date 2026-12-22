package com.example.healtapp.features.social.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.healtapp.core.ui.components.AppMessageBanner
import com.example.healtapp.core.ui.components.AppMessageType
import com.example.healtapp.core.ui.components.AppTextField

@Composable
fun CreateClubSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (name: String, description: String?, rules: String?, avatarUri: Uri?) -> Unit,
    isCreating: Boolean = false,
    error: String? = null,
) {
    if (!visible) return

    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var rules by rememberSaveable { mutableStateOf("") }
    var avatarUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var choosingPhoto by rememberSaveable { mutableStateOf(false) }
    val trimmedName = name.trim()
    val canCreate = trimmedName.length in 3..128 && !isCreating

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) avatarUri = uri
    }
    val openCamera = rememberSocialCameraLauncher("club_avatar") { avatarUri = it }

    Dialog(
        onDismissRequest = { if (!isCreating) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss, enabled = !isCreating) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                    Text("Новый канал", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    TextButton(
                        enabled = canCreate,
                        onClick = {
                            onConfirm(trimmedName, description.trim().ifBlank { null },
                                rules.trim().ifBlank { null }, avatarUri)
                        },
                    ) { Text(if (isCreating) "Создаём…" else "Создать") }
                }
                if (isCreating) LinearProgressIndicator(Modifier.fillMaxWidth()) else HorizontalDivider()

                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    error?.takeIf(String::isNotBlank)?.let { AppMessageBanner(text = it, type = AppMessageType.Error) }

                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box {
                            val selectedAvatar = avatarUri
                            val photoAction = if (selectedAvatar == null) "Добавить фото" else "Заменить фото"
                            Surface(
                                onClick = { choosingPhoto = true },
                                enabled = !isCreating,
                                modifier = Modifier.size(72.dp).semantics { contentDescription = photoAction },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            ) {
                                if (selectedAvatar != null) {
                                    AsyncImage(
                                        model = selectedAvatar,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                        contentScale = ContentScale.Crop,
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.PhotoCamera, contentDescription = null, modifier = Modifier.size(28.dp))
                                    }
                                }
                            }
                            DropdownMenu(expanded = choosingPhoto, onDismissRequest = { choosingPhoto = false }) {
                                DropdownMenuItem(
                                    text = { Text("Камера") },
                                    leadingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                                    onClick = { choosingPhoto = false; openCamera() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Галерея") },
                                    leadingIcon = { Icon(Icons.Filled.PhotoLibrary, contentDescription = null) },
                                    onClick = {
                                        choosingPhoto = false
                                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                )
                            }
                        }
                        if (avatarUri != null) {
                            TextButton(onClick = { avatarUri = null }, enabled = !isCreating) { Text("Убрать фото") }
                        } else {
                            Text(
                                "Фото канала",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    AppTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = "Название",
                        placeholder = "От 3 до 128 символов",
                        enabled = !isCreating,
                        isError = trimmedName.length > 128,
                    )
                    AppTextField(description, { description = it }, "Описание (необязательно)",
                        enabled = !isCreating, singleLine = false, maxLines = 4)
                    AppTextField(rules, { rules = it }, "Правила (необязательно)",
                        enabled = !isCreating, singleLine = false, maxLines = 4)
                }
            }
        }
    }
}
