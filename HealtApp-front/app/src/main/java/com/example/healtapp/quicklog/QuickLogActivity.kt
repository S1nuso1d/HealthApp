package com.example.healtapp.quicklog

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.healtapp.widget.WidgetHydrationActions
import kotlinx.coroutines.launch

/**
 * Невидимая активность для ярлыков на рабочем столе: добавляет воду одним нажатием,
 * не открывая приложение. Использует тот же путь (офлайн-очередь + синхронизация), что и виджеты.
 */
class QuickLogActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val amountMl = intent.getIntExtra(EXTRA_AMOUNT_ML, DEFAULT_AMOUNT_ML).coerceIn(50, 2000)
        val appContext = applicationContext
        lifecycleScope.launch {
            val queued = WidgetHydrationActions.addWater(appContext, amountMl)
            Toast.makeText(appContext, if (queued) "Вода $amountMl мл в очереди" else "Не удалось добавить воду. Откройте HealthApp.", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    companion object {
        const val EXTRA_AMOUNT_ML = "amount_ml"
        const val DEFAULT_AMOUNT_ML = 250
    }
}
