package com.example.healtapp.quicklog

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.healtapp.widget.WidgetHydrationActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Плитка в шторке быстрых настроек: одно касание — +250 мл воды. */
class WaterTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = "Вода +250 мл"
            updateTile()
        }
    }

    override fun onClick() {
        scope.launch {
            val queued = WidgetHydrationActions.addWater(applicationContext, 250)
            qsTile?.apply {
                state = if (queued) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = if (queued) "В очереди" else "Откройте HealthApp"
                updateTile()
            }
            delay(1500)
            qsTile?.apply {
                state = Tile.STATE_INACTIVE
                label = "Вода +250 мл"
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
