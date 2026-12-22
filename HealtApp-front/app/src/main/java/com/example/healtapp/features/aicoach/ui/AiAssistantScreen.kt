package com.example.healtapp.features.aicoach.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.healtapp.core.ui.theme.Dimens
import com.example.healtapp.core.ui.theme.screenBackgroundGradient
import com.example.healtapp.features.aicoach.presentation.AiAssistantViewModel
import com.example.healtapp.features.aicoach.presentation.AiSuggestedPrompts
import com.example.healtapp.features.aicoach.ui.components.AiAssistantMessage
import com.example.healtapp.features.aicoach.ui.components.AiChatHistorySheet
import com.example.healtapp.features.aicoach.ui.components.AiCoachHeader
import com.example.healtapp.features.aicoach.ui.components.AiComposerDock
import com.example.healtapp.features.aicoach.ui.components.AiInlineNotice
import com.example.healtapp.features.aicoach.ui.components.AiThinkingBubble
import com.example.healtapp.features.aicoach.ui.components.AiWelcomePanel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    onBack: () -> Unit = {},
) {
    val viewModel: AiAssistantViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        viewModel.refreshLlmStatus()
    }

    val hasUserMessages = uiState.messages.any { it.isUser }
    val showWelcome = !hasUserMessages && !uiState.isLoading
    val chatMessages = if (showWelcome) emptyList() else uiState.messages

    LaunchedEffect(chatMessages.size, uiState.isLoading) {
        val extra = when {
            uiState.isLoading && chatMessages.lastOrNull()?.isUser == true -> 1
            showWelcome -> 1
            else -> 0
        }
        val target = chatMessages.size + extra - 1
        if (target >= 0) {
            listState.animateScrollToItem(target)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(screenBackgroundGradient()))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
    ) {
        AiCoachHeader(
            onBack = onBack,
            llmAvailable = uiState.llmAvailable,
            onRefreshStatus = viewModel::refreshLlmStatus,
            onNewChat = viewModel::clearChat,
            onOpenHistory = viewModel::openHistorySheet,
            showNewChat = hasUserMessages,
            enabled = !uiState.isLoading,
            modifier = Modifier.padding(horizontal = Dimens.ScreenPadding).padding(top = Dimens.ScreenPadding),
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 20.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            uiState.info?.takeUnless { uiState.llmAvailable == false && it.startsWith("На сервере ИИ недоступен:") }
                ?.let { info ->
                    item(key = "info") {
                        AiInlineNotice(text = info, isError = false)
                    }
                }

            if (showWelcome) {
                item(key = "welcome") {
                    AiWelcomePanel(
                        onTopicClick = viewModel::sendTopicAnalysis,
                        prompts = AiSuggestedPrompts,
                        onPromptClick = viewModel::sendSuggestedPrompt,
                        enabled = !uiState.isLoading,
                    )
                }
            }

            items(chatMessages, key = { it.id }) { message ->
                AiAssistantMessage(message = message)
            }

            if (uiState.isLoading && chatMessages.lastOrNull()?.isUser == true) {
                item(key = "typing") {
                    AiThinkingBubble()
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            uiState.error?.let { err ->
                AiInlineNotice(
                    text = if (err.contains("LLM_ENABLED", ignoreCase = true)) "ИИ недоступен на сервере. Попробуйте позже." else err,
                    isError = true,
                    onDismiss = viewModel::clearError,
                )
            }
            Text(
                text = "ИИ не ставит диагноз и не заменяет консультацию врача.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AiComposerDock(
                value = uiState.input,
                onValueChange = viewModel::updateInput,
                onSend = { viewModel.sendMessage() },
                enabled = !uiState.isLoading,
            )
        }
    }

    if (uiState.showHistorySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::closeHistorySheet,
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                androidx.compose.material3.Text(
                    text = "История диалогов",
                    style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                AiChatHistorySheet(
                    sessions = uiState.historySessions,
                    modifier = Modifier.heightIn(max = 520.dp),
                )
            }
        }
    }
}
