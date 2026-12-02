package com.example.healtapp.quicklog

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.healtapp.R

/** Ярлыки при долгом нажатии на иконку приложения: «Вода +250 мл» и «Вода +500 мл». */
object QuickLogShortcuts {
    fun register(context: Context) {
        val shortcuts = listOf(250 to "Стакан воды", 500 to "Бутылка воды").map { (ml, label) ->
            ShortcutInfoCompat.Builder(context, "add_water_$ml")
                .setShortLabel(label)
                .setLongLabel("Добавить $ml мл воды")
                .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                .setIntent(
                    Intent(context, QuickLogActivity::class.java)
                        .setAction(Intent.ACTION_VIEW)
                        .putExtra(QuickLogActivity.EXTRA_AMOUNT_ML, ml),
                )
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}
