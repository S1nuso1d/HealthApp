package com.example.healtapp.features.activity.ui.components

import android.graphics.Color
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.healtapp.BuildConfig
import com.example.healtapp.features.activity.live.GpsPoint
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import okhttp3.Request
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.log.Logger
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory as P
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val HOST = "tiles.openfreemap.org"
private const val ROUTE = "healthapp-workout-route"
private const val MARKER = "healthapp-workout-marker"

internal fun isOpenFreeWorkoutPosition(latitude: Double, longitude: Double): Boolean =
    latitude in -85.05112878..85.05112878 && longitude in -180.0..180.0

internal fun isOpenFreeWorkoutRequest(request: Request): Boolean =
    request.method == "GET" && request.url.isHttps && request.url.host == HOST &&
        request.url.port == 443 && request.url.username.isEmpty() && request.url.password.isEmpty()

/** Mount only after explicit consent, with a known camera position. */
@Composable
internal fun OpenFreeWorkoutMap(
    points: List<GpsPoint>,
    latitude: Double,
    longitude: Double,
    headingDegrees: Float?,
    followUser: Boolean,
    onMapFailure: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestFailure by rememberUpdatedState(onMapFailure)
    if (!isOpenFreeWorkoutPosition(latitude, longitude)) {
        LaunchedEffect(latitude, longitude) { latestFailure() }
        return
    }

    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val theme = if (MaterialTheme.colorScheme.surface.luminance() < 0.4f) "dark" else "liberty"
    val styleUrl = "https://$HOST/styles/$theme"
    val center = LatLng(latitude, longitude)
    val latestCenter by rememberUpdatedState(center)
    val session = remember(context, owner, styleUrl) { WorkoutMapSession() }
    val view = remember(context, owner, styleUrl) {
        runCatching {
            MapLibre.getInstance(context.applicationContext)
            // Default SDK logs can contain tile URLs and thus viewport indices.
            Logger.setVerbosity(Logger.NONE)
            HttpRequestUtil.setOkHttpClient(session.network)
            val options = MapLibreMapOptions.createFromAttributes(context)
                .camera(CameraPosition.Builder().target(center).zoom(16.0).build())
                .textureMode(true)
                .logoEnabled(false)
                .attributionEnabled(false)
                .setPrefetchesTiles(false)
            MapView(context, options).also { it.onCreate(null) }
        }.getOrNull()
    }

    if (view == null) {
        DisposableEffect(session) { onDispose(session::close) }
        LaunchedEffect(session) { latestFailure() }
        return
    }

    DisposableEffect(owner, view) {
        val styleError = MapView.OnDidFailLoadingMapListener { session.failed = true }
        val rendered = MapView.OnDidFinishRenderingMapListener { fully ->
            if (fully && session.sources != null) session.rendered = true
        }
        view.addOnDidFailLoadingMapListener(styleError)
        view.addOnDidFinishRenderingMapListener(rendered)
        view.getMapAsync { map ->
            if (!session.active) return@getMapAsync
            try {
                map.cameraPosition = CameraPosition.Builder().target(latestCenter).zoom(16.0).build()
                map.setStyle(Style.Builder().fromUri(styleUrl)) { style ->
                    if (session.active) {
                        try {
                            session.sources = addWorkoutLayers(style, map)
                        } catch (_: RuntimeException) {
                            session.failed = true
                        }
                    }
                }
            } catch (_: RuntimeException) {
                session.failed = true
            }
        }

        var started = false
        fun pause() {
            if (session.resumed) {
                session.resumed = false
                view.onPause()
            }
        }
        fun stop() {
            pause()
            if (started) {
                started = false
                view.onStop()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    started = true
                    view.onStart()
                }
                Lifecycle.Event.ON_RESUME -> {
                    session.resumed = true
                    view.onResume()
                }
                Lifecycle.Event.ON_PAUSE -> pause()
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            session.close()
            stop()
            view.removeOnDidFailLoadingMapListener(styleError)
            view.removeOnDidFinishRenderingMapListener(rendered)
            view.onDestroy()
        }
    }

    LaunchedEffect(session, session.failed) {
        if (session.failed) latestFailure()
    }
    LaunchedEffect(session, session.resumed, session.rendered, session.failed) {
        if (session.resumed && !session.rendered && !session.failed) {
            delay(15_000)
            if (!session.rendered && !session.failed) latestFailure()
        }
    }
    val sources = session.sources
    val route = remember(points) { workoutRouteFeatures(points) }
    LaunchedEffect(sources, route) { sources?.route?.setGeoJson(route) }
    LaunchedEffect(sources, latitude, longitude, headingDegrees, followUser) {
        if (sources == null) return@LaunchedEffect
        val point = Feature.fromGeometry(Point.fromLngLat(longitude, latitude))
        // Heading is local metadata, not a map resource or request parameter.
        headingDegrees?.takeIf(Float::isFinite)?.let { point.addNumberProperty("heading", it) }
        sources.marker.setGeoJson(point)
        if (followUser && sources.map.cameraPosition.target != center) {
            sources.map.cameraPosition = CameraPosition.Builder(sources.map.cameraPosition).target(center).build()
        }
    }

    Box(modifier.fillMaxSize()) {
        key(view) { AndroidView(factory = { view }, modifier = Modifier.fillMaxSize()) }
        val caption = if (session.rendered) {
            "OpenFreeMap · © OpenMapTiles · © OpenStreetMap contributors"
        } else {
            "Загружаем карту OpenFreeMap…"
        }
        WorkoutMapCaption(caption, Modifier.align(Alignment.TopCenter),
            attributionUrl = if (session.rendered) "https://openfreemap.org/#attribution" else null)
    }
}

private data class WorkoutMapSources(val map: MapLibreMap, val route: GeoJsonSource, val marker: GeoJsonSource)

private class WorkoutMapSession {
    @Volatile
    var active = true
        private set
    var resumed by mutableStateOf(false)
    var rendered by mutableStateOf(false)
    var failed by mutableStateOf(false)
    var sources by mutableStateOf<WorkoutMapSources?>(null)
    private val main = Handler(Looper.getMainLooper())
    val network: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(false)
        .callTimeout(10, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val request = chain.request()
            if (!active || !isOpenFreeWorkoutRequest(request)) {
                if (active) reportNetworkFailure()
                throw IOException("Map resource request refused")
            }
            try {
                chain.proceed(
                    request.newBuilder()
                        .header("User-Agent", "HealthApp/${BuildConfig.VERSION_NAME} (Android; OpenFreeMap)")
                        .removeHeader("Authorization")
                        .removeHeader("Cookie")
                        .removeHeader("Referer")
                        .build(),
                ).also { response ->
                    val code = response.code
                    if ((code in 300..399 && code != 304) || code == 401 || code == 403 || code == 429 || code >= 500) {
                        reportNetworkFailure()
                    }
                }
            } catch (error: IOException) {
                if (!chain.call().isCanceled()) reportNetworkFailure()
                throw error
            }
        }.build()

    private fun reportNetworkFailure() {
        main.post { if (active && resumed) failed = true }
    }

    fun close() {
        active = false
        network.dispatcher.cancelAll()
        network.connectionPool.evictAll()
    }
}

internal fun workoutRouteFeatures(points: List<GpsPoint>): FeatureCollection {
    val track = points.filter { isOpenFreeWorkoutPosition(it.lat, it.lon) }
        .map { Point.fromLngLat(it.lon, it.lat) }
    val features = if (track.size >= 2) listOf(Feature.fromGeometry(LineString.fromLngLats(track))) else emptyList()
    return FeatureCollection.fromFeatures(features)
}

private fun addWorkoutLayers(style: Style, map: MapLibreMap): WorkoutMapSources {
    val empty = FeatureCollection.fromFeatures(emptyList<Feature>())
    val route = GeoJsonSource(ROUTE, empty)
    val marker = GeoJsonSource(MARKER, empty)
    val color = Color.rgb(0, 130, 95)
    style.addSource(route)
    style.addSource(marker)
    style.addLayer(
        LineLayer("healthapp-route-outline", ROUTE).withProperties(
            P.lineColor(Color.WHITE), P.lineWidth(7f),
            P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        LineLayer("healthapp-route-line", ROUTE).withProperties(
            P.lineColor(color), P.lineWidth(4f),
            P.lineCap(Property.LINE_CAP_ROUND), P.lineJoin(Property.LINE_JOIN_ROUND),
        ),
    )
    style.addLayer(
        CircleLayer("healthapp-route-location", MARKER).withProperties(
            P.circleColor(color), P.circleRadius(7f), P.circleStrokeColor(Color.WHITE), P.circleStrokeWidth(2f),
        ),
    )
    return WorkoutMapSources(map, route, marker)
}
