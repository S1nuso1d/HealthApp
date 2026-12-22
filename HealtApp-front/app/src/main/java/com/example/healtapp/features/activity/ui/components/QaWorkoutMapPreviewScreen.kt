package com.example.healtapp.features.activity.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.healtapp.BuildConfig
import com.example.healtapp.features.activity.live.GpsPoint

/** QA-only real tile preview using fixed PUBLIC city coordinates, no GPS permission or session. */
@Composable
internal fun QaWorkoutMapPreviewScreen(onBack: () -> Unit) {
    if (!BuildConfig.UI_AUDIT) return
    val points = remember {
        listOf(
            GpsPoint(55.7556, 37.6154, 0),
            GpsPoint(55.7560, 37.6161, 1000),
            GpsPoint(55.7562, 37.6170, 2000),
        )
    }
    var online by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize()) {
        LiveWorkoutMap(points, headingDegrees = 65f, onlineEnabled = online, mapFailed = failed,
            onMapFailure = { failed = true }, modifier = Modifier.fillMaxSize())
        Row(
            Modifier.fillMaxWidth().safeDrawingPadding().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
            Column(Modifier.weight(1f)) {
                Text("QA · карта", style = MaterialTheme.typography.titleLarge)
                Text("Синтетический маршрут · без GPS", style = MaterialTheme.typography.labelSmall)
            }
            WorkoutMapModeButton(onlineEnabled = online, onOnlineChange = { enabled ->
                online = enabled
                failed = false
            })
        }
        WorkoutMapFooter(
            mode = workoutMapMode(online, failed, WorkoutMapPosition(points.last().lat, points.last().lon)),
            hasPosition = true,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(12.dp),
        )
    }
}