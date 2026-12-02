package com.example.healtapp.core.ui.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Лёгкая тактильная отдача для основных действий (кнопки, добавление воды и т.п.).
 * Уважает системную настройку «Вибрация при касании»: если она выключена, ничего не произойдёт.
 */
class AppHaptics internal constructor(private val perform: (HapticFeedbackType) -> Unit) {
    /** Короткий «тик» — подтверждение нажатия. */
    fun tick() = perform(HapticFeedbackType.TextHandleMove)

    /** Более заметный отклик — достижение цели, завершение действия. */
    fun strong() = perform(HapticFeedbackType.LongPress)
}

@Composable
fun rememberAppHaptics(): AppHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { AppHaptics { type -> feedback.performHapticFeedback(type) } }
}
