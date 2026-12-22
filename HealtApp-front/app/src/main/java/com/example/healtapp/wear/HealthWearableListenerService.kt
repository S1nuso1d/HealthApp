package com.example.healtapp.wear

import com.example.healtapp.widget.WidgetHydrationActions
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@AndroidEntryPoint
class HealthWearableListenerService : WearableListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        if (messageEvent.path != "/water/add" || messageEvent.data.size !in 1..128) return
        val marker = messageEvent.data.toString(Charsets.UTF_8)
        serviceScope.launch {
            // An unbound, older watch message cannot identify the account or date it was for.
            WidgetHydrationActions.addWater(applicationContext, 250, expectedSessionMarker = marker)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
