package com.example.healtapp.data.preferences

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * «Мягкий режим» для тех, кому цифры еды и веса вредят: скрывает калории, вес, ИМТ и динамику веса,
 * отключает напоминания о взвешивании. Выключен по умолчанию; включается в профиле.
 *
 * Состояние хранится в SharedPreferences и дублируется в StateFlow, чтобы экраны реагировали сразу.
 * Вызовите [init] один раз при старте (MainActivity).
 */
object GentleMode {
    private const val PREFS = "gentle_mode"
    private const val KEY_ENABLED = "enabled"

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    fun init(context: Context) {
        _enabled.value = isEnabled(context)
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, false)

    fun set(context: Context, value: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, value).apply()
        _enabled.value = value
    }
}
