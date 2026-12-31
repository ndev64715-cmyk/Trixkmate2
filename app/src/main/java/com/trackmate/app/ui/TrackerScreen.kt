package com.trackmate.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.trackmate.app.TrackPoint
import kotlinx.coroutines.flow.StateFlow
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline

@Composable
fun TrackMateScreen(
    points: StateFlow<List<TrackPoint>>,
    isTracking: StateFlow<Boolean>,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit
) {
    val trackedPoints by points.collectAsState()
    val tracking by isTracking.collectAsState()

    val context = LocalContext.current
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(15.0)
            controller.setCenter(GeoPoint(51.5, -0.13))
        }
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) mapView.onResume()
            if (event == Lifecycle.Event.ON_PAUSE) mapView.onPause()
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.weight(1f),
            factory = { mapView },
            update = { map ->
                map.overlays.removeAll { it is Polyline }
                if (trackedPoints.size >= 2) {
                    val line = Polyline(map)
                    line.setPoints(trackedPoints.map { GeoPoint(it.lat, it.lon) })
                    map.overlays.add(line)
                }
                trackedPoints.lastOrNull()?.let { map.controller.setCenter(GeoPoint(it.lat, it.lon)) }
                map.invalidate()
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(onClick = onStart, enabled = !tracking) {
                Text("Start")
            }
            Button(onClick = onStop, enabled = tracking) {
                Text("Stop")
            }
            Button(onClick = onClear, enabled = !tracking && trackedPoints.isNotEmpty()) {
                Text("Clear")
            }
            Text("${trackedPoints.size} pts")
        }
    }
}
