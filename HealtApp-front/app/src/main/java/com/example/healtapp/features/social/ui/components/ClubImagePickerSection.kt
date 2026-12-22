package com.example.healtapp.features.social.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Surface
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.healtapp.BuildConfig

fun createSocialCameraUri(context: android.content.Context, filePrefix: String): Uri {
    val dir = java.io.File(context.cacheDir, "camera").apply { mkdirs() }
    val file = java.io.File(dir, "${filePrefix}_${System.currentTimeMillis()}.jpg")
    return FileProvider.getUriForFile(
        context,
        "${BuildConfig.APPLICATION_ID}.fileprovider",
        file,
    )
}

fun launchClubCamera(context: android.content.Context, onUri: (Uri) -> Unit) {
    onUri(createSocialCameraUri(context, "club_avatar"))
}

@Composable
fun rememberSocialCameraLauncher(
    filePrefix: String,
    onCaptured: (Uri) -> Unit,
): () -> Unit {
    val context = LocalContext.current
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) onCaptured(uri)
    }

    val requestCameraPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = createSocialCameraUri(context, filePrefix)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        }
    }

    return {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED -> {
                val uri = createSocialCameraUri(context, filePrefix)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            }
            else -> requestCameraPermission.launch(Manifest.permission.CAMERA)
        }
    }
}

@Composable
fun ClubImagePickerSection(
    clubName: String,
    avatarUri: Uri?,
    existingAvatarUrl: String? = null,
    onAvatarChange: (Uri?) -> Unit,
    modifier: Modifier = Modifier,
    previewSize: Dp = 72.dp,
) {
    var choosingPhoto by remember { mutableStateOf(false) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(onAvatarChange)
    }
    val openCamera = rememberSocialCameraLauncher("club_avatar") { onAvatarChange(it) }
    val selectedImage = avatarUri ?: existingAvatarUrl?.takeIf { it.isNotBlank() }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            Surface(
                onClick = { choosingPhoto = true },
                modifier = Modifier.size(previewSize).semantics {
                    contentDescription = if (selectedImage == null) "Добавить фото" else "Заменить фото"
                },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) {
                if (selectedImage != null) {
                    AsyncImage(
                        model = selectedImage,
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
                        pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                )
            }
        }
        if (avatarUri != null) {
            TextButton(onClick = { onAvatarChange(null) }) { Text("Отменить выбор фото") }
        } else {
            Text("Фото канала", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}