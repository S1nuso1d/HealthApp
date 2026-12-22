package com.example.healtapp.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.screenBackgroundGradient

val LocalFloatingNavPadding = compositionLocalOf { 0.dp }

@Composable
fun AppScreen(
    title: String? = null,
    subtitle: String? = null,
    headerIcon: ImageVector? = null,
    headerLeading: (@Composable () -> Unit)? = null,
    onHeaderLeadingClick: (() -> Unit)? = null,
    onNavigateBack: (() -> Unit)? = null,
    scrollable: Boolean = true,
    scrollStateKey: String? = null,
    contentPadding: PaddingValues = PaddingValues(Dimens.ScreenPadding),
    /** Доп. отступ в конце прокручиваемого контента (например под FAB). */
    extraBottomPadding: Dp = 0.dp,
    onScrollOffsetChanged: ((Int) -> Unit)? = null,
    centerTitle: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val floatingNavPadding = LocalFloatingNavPadding.current
    val colors = screenBackgroundGradient()
    val scrollState = rememberSaveableScrollState(key = scrollStateKey ?: title)

    LaunchedEffect(scrollState, onScrollOffsetChanged) {
        if (onScrollOffsetChanged == null) return@LaunchedEffect
        snapshotFlow { scrollState.value }
            .distinctUntilChanged()
            .collectLatest(onScrollOffsetChanged)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(brush = Brush.verticalGradient(colors))
            // Градиент рисуется во всё окно, а контент отступает от статус-бара,
            // вырезов, клавиатуры и — на экранах без нижней навигации — от нав-бара.
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (scrollable) {
                        Modifier.verticalScroll(state = scrollState)
                    } else {
                        Modifier.fillMaxSize()
                    },
                )
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceL),
        ) {
            if (title != null) {
                ScreenHeader(
                    title = title,
                    subtitle = subtitle,
                    icon = if (headerLeading == null) headerIcon else null,
                    leadingContent = headerLeading,
                    onLeadingClick = onHeaderLeadingClick,
                    onBackClick = onNavigateBack,
                    centerTitle = centerTitle,
                )
            }
            content()
            if (extraBottomPadding + floatingNavPadding > 0.dp) {
                Spacer(Modifier.height(extraBottomPadding + floatingNavPadding))
            }
        }
    }
}
