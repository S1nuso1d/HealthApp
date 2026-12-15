package com.example.healtapp.features.activity.ui.components

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.location.LocationManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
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

/**
 * Carto Voyager — актуальные OSM-данные, привычный стиль.
 * С 2026 нужен бесплатный API-ключ ([BuildConfig.CARTO_API_KEY]);
 * без ключа CDN отдаёт тайлы с водяным знаком «API KEY REQUIRED».
 */
private fun cartoVoyagerTiles(apiKey: String): OnlineTileSourceBase {
    val keySuffix = apiKey.trim().takeIf { it.isNotEmpty() }?.let { "?key=$it" }.orEmpty()
    return object : XYTileSource(
        if (keySuffix.isEmpty()) "CartoVoyager" else "CartoVoyagerKeyed",
        1,
        20,
        256,
        ".png",
        arrayOf(
            "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://c.basemaps.cartocdn.com/rastertiles/voyager/",
            "https://d.basemaps.cartocdn.com/rastertiles/voyager/",
        ),
        "© OpenStreetMap, © CARTO",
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
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val arrowBitmap = remember { createHeadingArrowBitmap() }
    val fallbackCenter = remember {
        lastKnownGeoPoint(context) ?: GeoPoint(55.7558, 37.6173)
    }

    val mapView = remember {
        ensureOsmConfig(context)
        MapView(context).apply {
            setTileSource(cartoVoyagerTiles(BuildConfig.CARTO_API_KEY))
            setMultiTouchControls(true)
            setBuiltInZoomControls(false)
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            controller.setZoom(16.0)
            controller.setCenter(fallbackCenter)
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

    AndroidView(
        factory = { mapView },
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp)),
        update = { map ->
            val track = points.map { GeoPoint(it.lat, it.lon) }
            val last = track.lastOrNull()
                ?: previewLat?.let { lat ->
                    previewLon?.let { lon -> GeoPoint(lat, lon) }
                }
                ?: fallbackCenter

            map.overlays.removeAll { it is Polyline || it is Marker }

            if (track.size >= 2) {
                map.overlays.add(
                    Polyline().apply {
                        setPoints(track)
                        outlinePaint.strokeWidth = 14f
                        outlinePaint.color = 0xFF1FA97A.toInt()
                    },
                )
            }

            map.overlays.add(
                Marker(map).apply {
                    position = last
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = android.graphics.drawable.BitmapDrawable(context.resources, arrowBitmap)
                    setFlat(true)
                    rotation = headingDegrees ?: 0f
                    title = "Вы"
                },
            )
            if (followUser) {
                map.controller.setCenter(last)
            }
            map.invalidate()
        },
    )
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
    // Сбрасываем кэш без ключа / старые Esri-тайлы, чтобы не залипал водяной знак.
    runCatching {
        val tiles = context.cacheDir.resolve("osmdroid/tiles")
        tiles.listFiles()?.forEach { dir ->
            if (!dir.isDirectory) return@forEach
            val name = dir.name
            val drop = name.contains("Esri", ignoreCase = true) ||
                name.contains("OSM", ignoreCase = true) ||
                (name.contains("Carto", ignoreCase = true) &&
                    BuildConfig.CARTO_API_KEY.isNotBlank() &&
                    !name.contains("Keyed", ignoreCase = true))
            if (drop) dir.deleteRecursively()
        }
    }
}

private fun lastKnownGeoPoint(context: Context): GeoPoint? {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
    if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
        return null
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
    val providers = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    )
    var best: android.location.Location? = null
    for (provider in providers) {
        val loc = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
        if (best == null || loc.time > best.time) best = loc
    }
    return best?.let { GeoPoint(it.latitude, it.longitude) }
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
