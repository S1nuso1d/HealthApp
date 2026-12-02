package com.example.healtapp.features.meal.presentation

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.healtapp.core.common.UserFacingMessages
import com.example.healtapp.data.network.api.MealApi
import com.example.healtapp.data.network.dto.meal.LabelParsedDto
import com.example.healtapp.features.meal.ui.LabelImagePreparer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import javax.inject.Inject

data class LabelScanState(
    val loading: Boolean = false,
    /** Результат ждёт, пока форма его применит (после этого вызывается consume()). */
    val result: LabelParsedDto? = null,
    val error: String? = null,
)

/** Фото этикетки -> КБЖУ. Числа всегда попадают в форму, где пользователь их проверяет и правит. */
@HiltViewModel
class LabelScanViewModel @Inject constructor(
    private val mealApi: MealApi,
) : ViewModel() {

    private val _state = MutableStateFlow(LabelScanState())
    val state: StateFlow<LabelScanState> = _state.asStateFlow()

    fun recognize(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            _state.value = LabelScanState(loading = true)
            runCatching {
                val file = withContext(Dispatchers.IO) { LabelImagePreparer.prepare(appContext, uri) }
                try {
                    val part = MultipartBody.Part.createFormData(
                        "file",
                        file.name,
                        file.asRequestBody("image/jpeg".toMediaType()),
                    )
                    mealApi.recognizeLabel(part).parsed
                } finally {
                    file.delete()
                }
            }.onSuccess { parsed ->
                _state.value = LabelScanState(result = parsed)
            }.onFailure { t ->
                _state.value = LabelScanState(
                    error = UserFacingMessages.fromThrowable(t, "Не удалось распознать фото. Введите значения вручную."),
                )
            }
        }
    }

    fun consume() {
        _state.value = _state.value.copy(result = null)
    }
}
