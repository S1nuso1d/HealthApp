package com.example.healtapp.features.activity.ui.components

import com.example.healtapp.features.activity.live.GpsPoint
import okhttp3.Request
import org.junit.Assert.*
import org.junit.Test
import org.maplibre.geojson.LineString

class OpenFreeWorkoutMapTest {
    @Test
    fun onlyCredentialFreeProviderHttpsGetIsAllowed() {
        fun request(url: String) = Request.Builder().url(url).build()

        assertTrue(isOpenFreeWorkoutRequest(request("https://tiles.openfreemap.org/styles/liberty")))
        assertFalse(isOpenFreeWorkoutRequest(request("http://tiles.openfreemap.org/styles/liberty")))
        assertFalse(isOpenFreeWorkoutRequest(request("https://tiles.openfreemap.org.evil.test/styles/liberty")))
        assertFalse(isOpenFreeWorkoutRequest(request("https://name@tiles.openfreemap.org/styles/liberty")))
        assertFalse(isOpenFreeWorkoutRequest(request("https://tiles.openfreemap.org:8443/styles/liberty")))
        assertFalse(isOpenFreeWorkoutRequest(request("https://tiles.openfreemap.org/").newBuilder().head().build()))
    }

    @Test
    fun localLineUsesLongitudeLatitudeWithoutDiaryMetadata() {
        val points = listOf(
            GpsPoint(48.8584, 2.2945, 4000, altitude = 123.0),
            GpsPoint(48.8589, 2.2949, 8000, altitude = 125.0),
        )
        val feature = workoutRouteFeatures(points).features()!!.single()
        val path = (feature.geometry() as LineString).coordinates()
        assertEquals(2.2945, path.first().longitude(), 0.0000001)
        assertEquals(48.8584, path.first().latitude(), 0.0000001)
        assertEquals(2.2949, path.last().longitude(), 0.0000001)
        assertTrue(feature.properties()?.entrySet().isNullOrEmpty())
        assertTrue(workoutRouteFeatures(points.take(1)).features().isNullOrEmpty())
        assertFalse(isOpenFreeWorkoutPosition(Double.NaN, 0.0))
        assertFalse(isOpenFreeWorkoutPosition(89.0, 0.0))
        assertFalse(isOpenFreeWorkoutPosition(0.0, Double.POSITIVE_INFINITY))
    }
}
