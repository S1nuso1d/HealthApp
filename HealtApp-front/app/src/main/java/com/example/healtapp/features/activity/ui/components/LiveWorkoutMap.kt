package com.example.healtapp.features.activity.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.healtapp.features.activity.live.GpsPoint

internal data class WorkoutMapPosition(val latitude: Double, val longitude: Double)
internal enum class WorkoutMapMode { Local, WaitingForGps, Online, Unavailable }

internal fun validWorkoutPosition(latitude: Double?, longitude: Double?): WorkoutMapPosition? {
    if (latitude == null || longitude == null || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
    return WorkoutMapPosition(latitude, longitude)
}

internal fun workoutMapMode(onlineEnabled: Boolean, failed: Boolean, position: WorkoutMapPosition?): WorkoutMapMode = when {
    !onlineEnabled -> WorkoutMapMode.Local
    failed -> WorkoutMapMode.Unavailable
    position == null -> WorkoutMapMode.WaitingForGps
    position.latitude !in -85.05112878..85.05112878 -> WorkoutMapMode.Unavailable
    else -> WorkoutMapMode.Online
}

/** Never instantiate a network map unless the user enabled it in this workout and we have a fix. */
@Composable
fun LiveWorkoutMap(
    points: List<GpsPoint>,
    headingDegrees: Float?,
    previewLat: Double? = null,
    previewLon: Double? = null,
    followUser: Boolean = true,
    onlineEnabled: Boolean = false,
    mapFailed: Boolean = false,
    onMapFailure: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val track = remember(points) { points.filter { validWorkoutPosition(it.lat, it.lon) != null } }
    val position = track.lastOrNull()?.let { validWorkoutPosition(it.lat, it.lon) }
        ?: validWorkoutPosition(previewLat, previewLon)
    val mode = workoutMapMode(onlineEnabled, mapFailed, position)
    if (mode == WorkoutMapMode.Online && position != null) {
        OpenFreeWorkoutMap(
            points = track,
            latitude = position.latitude,
            longitude = position.longitude,
            headingDegrees = headingDegrees,
            followUser = followUser,
            onMapFailure = onMapFailure,
            modifier = modifier,
        )
    } else {
        val status = when (mode) {
            WorkoutMapMode.WaitingForGps -> "Онлайн-карта появится после определения GPS"
            WorkoutMapMode.Unavailable -> "Карта недоступна · GPS-схема"
            else -> null
        }
        OfflineWorkoutRoute(
            points = track,
            hasPosition = position != null,
            headingDegrees = headingDegrees,
            statusOverride = status,
            modifier = modifier,
        )
    }
}