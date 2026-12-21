package com.example.healtapp.features.meal.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun MealPhotoPrompt(
    onDismiss: () -> Unit,
    onPhoto: (File) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var cameraUri by rememberSaveable {
        mutableStateOf<String?>(null)
    }

    var processing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun clearCameraFile(uri: Uri?) {
        if (uri != null) {
            runCatching {
                context.contentResolver.delete(uri, null, null)
            }
        }
        cameraUri = null
    }

    fun preparePhoto(uri: Uri, fromCamera: Boolean) {
        if (processing) return

        processing = true
        error = null

        scope.launch {
            var prepared: File? = null

            try {
                prepared = withContext(Dispatchers.IO) {
                    LabelImagePreparer.prepare(context, uri)
                }

                val image = requireNotNull(prepared)

                require(image.length() in 1L..6_000_000L) {
                    "Не удалось подготовить изображение"
                }

                onPhoto(image)
                prepared = null
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Не удалось обработать фото"
            } finally {
                prepared?.delete()

                if (fromCamera) {
                    clearCameraFile(uri)
                }

                processing = false
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = cameraUri?.let(Uri::parse)

        if (success && uri != null) {
            preparePhoto(uri, fromCamera = true)
        } else {
            clearCameraFile(uri)
        }
    }

    fun launchCamera() {
        error = null

        try {
            val uri = createLabelCameraUri(context)
            cameraUri = uri.toString()
            cameraLauncher.launch(uri)
        } catch (e: Exception) {
            clearCameraFile(cameraUri?.let(Uri::parse))
            error = "Не удалось открыть камеру"
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            error = "Разрешите доступ к камере или выберите фото из галереи"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let {
            preparePhoto(it, fromCamera = false)
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (!processing) onDismiss()
        },
        title = {
            Text("Распознавание еды")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Сфотографируйте блюдо или выберите изображение из галереи.",
                    style = MaterialTheme.typography.bodyMedium,
                )

                if (processing) {
                    CircularProgressIndicator()
                    Text("Подготавливаем фотографию...")
                }

                error?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !processing,
                    onClick = {
                        if (
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            launchCamera()
                        } else {
                            permissionLauncher.launch(
                                Manifest.permission.CAMERA,
                            )
                        }
                    },
                ) {
                    Text("Сделать фото")
                }

                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !processing,
                    onClick = {
                        try {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts
                                        .PickVisualMedia.ImageOnly,
                                ),
                            )
                        } catch (e: Exception) {
                            error = "Не удалось открыть галерею"
                        }
                    },
                ) {
                    Text("Выбрать из галереи")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processing,
                onClick = onDismiss,
            ) {
                Text("Отмена")
            }
        },
    )
}