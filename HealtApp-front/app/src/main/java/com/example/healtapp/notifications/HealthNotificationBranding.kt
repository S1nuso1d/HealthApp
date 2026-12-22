package com.example.healtapp.notifications

import android.content.Context
import android.graphics.Bitmap
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.healtapp.R
import kotlin.math.roundToInt

/** System UI tints the small silhouette; the optional large icon keeps the actual launcher artwork. */
internal fun NotificationCompat.Builder.withHealthAppBranding(context: Context): NotificationCompat.Builder {
    setSmallIcon(R.drawable.healthapp_notification_small)
    NotificationLauncherIcon.bitmap(context)?.let { setLargeIcon(it) }
    return this
}

private object NotificationLauncherIcon {
    private var cachedSize = 0
    private var cached: Bitmap? = null

    @Synchronized
    fun bitmap(context: Context): Bitmap? {
        val size = (48 * context.resources.displayMetrics.density).roundToInt().coerceIn(1, 192)
        if (cachedSize != size || cached == null) {
            cached = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap(size, size)
            cachedSize = size
        }
        return cached
    }
}
