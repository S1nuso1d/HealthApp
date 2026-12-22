package com.example.healtapp.features.profile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.example.healtapp.core.ui.animation.appMotionEnabled
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.healtapp.core.ui.theme.contentPrimaryColor
import com.example.healtapp.core.ui.theme.screenBackgroundGradient


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileFormSheet(
    visible: Boolean,
    title: String,
    subtitle: String? = null,
    onDismiss: () -> Unit,
    limitHeight: Boolean = false,
    submitError: String? = null,
    scrollState: ScrollState? = null,
    animateDismiss: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (!visible) return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val motion = animateDismiss && appMotionEnabled()
    var isClosing by remember { mutableStateOf(false) }
    var dismissalSent by remember { mutableStateOf(false) }
    val dismissOnce: () -> Unit = {
        if (!dismissalSent) {
            dismissalSent = true
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = if (animateDismiss) dismissOnce else onDismiss,
        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)),
        sheetState = sheetState,
        containerColor = screenBackgroundGradient().first(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (limitHeight) Modifier.heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.80f).dp) else Modifier)
                .verticalScroll(scrollState ?: rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentPrimaryColor(),
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    enabled = !isClosing,
                    onClick = {
                        if (!animateDismiss) {
                            onDismiss()
                        } else if (!isClosing && !dismissalSent) {
                            focus.clearFocus()
                            keyboard?.hide()
                            if (!motion) {
                                dismissOnce()
                            } else {
                                isClosing = true
                                scope.launch {
                                    try {
                                        sheetState.hide()
                                        if (!sheetState.isVisible) dismissOnce()
                                    } finally {
                                        isClosing = false
                                    }
                                }
                            }
                        }
                    },
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Закрыть")
                }
            }
            content()
            submitError?.let {
                com.example.healtapp.core.ui.components.AppMessageBanner(
                    text = it,
                    type = com.example.healtapp.core.ui.components.AppMessageType.Error,
                )
            }
        }
    }
}
