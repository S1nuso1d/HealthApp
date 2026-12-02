package com.example.healtapp.features.weekly.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.data.network.api.AnalyticsApi
import com.example.healtapp.data.network.dto.analytics.WeeklyStoryDto
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class WeeklyStoryState(
    val loading: Boolean = true,
    val story: WeeklyStoryDto? = null,
    val failed: Boolean = false,
)

@HiltViewModel
class WeeklyStoryViewModel @Inject constructor(
    private val api: AnalyticsApi,
) : ViewModel() {

    private val _state = MutableStateFlow(WeeklyStoryState())
    val state: StateFlow<WeeklyStoryState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = WeeklyStoryState(loading = true)
            runCatching { api.getWeeklyStory() }
                .onSuccess { _state.value = WeeklyStoryState(loading = false, story = it) }
                .onFailure { _state.value = WeeklyStoryState(loading = false, failed = true) }
        }
    }
}
