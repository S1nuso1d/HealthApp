package com.example.healtapp.features.daytag

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.DayTagApi
import com.example.healtapp.data.network.dto.daytag.DayTagRequestDto
import android.content.Context
import com.example.healtapp.notifications.QuietMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

/** Пометка сегодняшнего дня. Ошибки сети не показываем: пометка необязательная. */
@HiltViewModel
class DayTagViewModel @Inject constructor(
    private val api: DayTagApi,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** ill / travel / stress или null, если день обычный. */
    private val _tag = MutableStateFlow<String?>(null)
    val tag: StateFlow<String?> = _tag.asStateFlow()

    private val today: String get() = LocalDate.now().toString()

    init {
        viewModelScope.launch {
            runCatching { api.list(days = 2) }
                .onSuccess { tags ->
                    _tag.value = tags.firstOrNull { it.day == today }?.tag
                    QuietMode.setForToday(context, _tag.value == "ill")
                }
        }
    }

    /** Повторное нажатие на выбранную пометку снимает её. */
    fun toggle(tag: String) {
        val previous = _tag.value
        val next = if (previous == tag) null else tag
        _tag.value = next
        QuietMode.setForToday(context, next == "ill")
        viewModelScope.launch {
            runCatching {
                if (next == null) api.clear(today) else api.set(today, DayTagRequestDto(next))
            }.onFailure {
                _tag.value = previous
                QuietMode.setForToday(context, previous == "ill")
            }
        }
    }
}
