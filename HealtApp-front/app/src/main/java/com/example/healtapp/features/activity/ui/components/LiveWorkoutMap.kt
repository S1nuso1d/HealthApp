package com.example.healtapp.features.activity.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.healtapp.BuildConfig
import com.example.healtapp.features.activity.live.GpsPoint
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/** Configured CARTO Voyager; do not request fallback watermark tiles without a key. */
private fun cartoVoyagerTiles(apiKey: String): OnlineTileSourceBase {
    val keySuffix = "?key=" + Uri.encode(apiKey)
    return object : XYTileSource(
        "CartoVoyagerKeyed",
        1,
        20,
        256,
        ".png",
        arrayOf("https://basemaps.cartocdn.com/rastertiles/voyager/"),
        "© OpenStreetMap contributors, © CARTO",
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            val z = MapTileIndex.getZoom(pMapTileIndex)
            val x = MapTileIndex.getX(pMapTileIndex)
            val y = MapTileIndex.getY(pMapTileIndex)
            return baseUrl + z + "/" + x + "/" + y + mImageFilenameEnding + keySuffix
        }
    }
}

@Composable
fun LiveWorkoutMap(
    points: List<GpsPoint>,
    headingDegrees: Float?,
    previewLat: Double? = null,
    previewLon: Double? = null,
    followUser: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val apiKey = BuildConfig.CARTO_API_KEY.trim()
    val track = remember(points) {
        points.filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 }
    }
    val currentPoint = track.lastOrNull()?.let { GeoPoint(it.lat, it.lon) }
        ?: if (previewLat != null && previewLon != null &&
            previewLat in -90.0..90.0 && previewLon in -180.0..180.0
        ) GeoPoint(previewLat, previewLon) else null
    if (apiKey.isEmpty() || currentPoint == null) {
        OfflineWorkoutRoute(
            points = track,
            hasPosition = currentPoint != null,
            headingDegrees = headingDegrees,
            hasMapProvider = apiKey.isNotEmpty(),
            modifier = modifier,
        )
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val arrowBitmap = remember { createHeadingArrowBitmap() }

    val mapView = remember {
        ensureOsmConfig(context)
        MapView(context).apply {
            setTileSource(cartoVoyagerTiles(apiKey))
            setMultiTouchControls(true)
            setBuiltInZoomControls(false)
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            controller.setZoom(16.0)
            controller.setCenter(currentPoint)
            isTilesScaledToDpi = true
            invalidate()
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(modifier.fillMaxSize().clip(RoundedCornerShape(22.dp))) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { map ->
                val geoTrack = track.map { GeoPoint(it.lat, it.lon) }
                map.overlays.removeAll { it is Polyline || it is Marker }

                if (geoTrack.size >= 2) {
                    map.overlays.add(
                        Polyline().apply {
                            setPoints(geoTrack)
                            outlinePaint.strokeWidth = 14f
                            outlinePaint.color = 0xFF1FA97A.toInt()
                        },
                    )
                }

                map.overlays.add(
                    Marker(map).apply {
                        position = currentPoint
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = android.graphics.drawable.BitmapDrawable(context.resources, arrowBitmap)
                        setFlat(true)
                        rotation = headingDegrees ?: 0f
                        title = "Вы"
                    },
                )
                if (followUser) {
                    map.controller.setCenter(currentPoint)
                }
                map.invalidate()
            },
        )
        WorkoutMapCaption("© OpenStreetMap contributors, © CARTO", Modifier.align(Alignment.TopCenter))
    }
}

private fun ensureOsmConfig(context: Context) {
    val cfg = Configuration.getInstance()
    val prefs = context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
    cfg.load(context, prefs)
    val ua = "HealthApp/${BuildConfig.VERSION_NAME} (${context.packageName})"
    cfg.userAgentValue = ua
    System.setProperty("http.agent", ua)
    cfg.osmdroidBasePath = context.cacheDir.resolve("osmdroid")
    cfg.osmdroidTileCache = context.cacheDir.resolve("osmdroid/tiles")
    cfg.tileDownloadThreads = 4
    cfg.tileDownloadMaxQueueSize = 40
}

private fun createHeadingArrowBitmap(): Bitmap {
    val size = 96
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF1FA97A.toInt()
        style = Paint.Style.FILL
    }
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    val path = Path().apply {
        moveTo(size / 2f, 10f)
        lineTo(size - 14f, size - 16f)
        lineTo(size / 2f, size - 30f)
        lineTo(14f, size - 16f)
        close()
    }
    canvas.drawPath(path, fill)
    canvas.drawPath(path, stroke)
    return bitmap
}
