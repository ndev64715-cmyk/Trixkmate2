package com.trackmate.app

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

data class TrackPoint(val lat: Double, val lon: Double)

class TrackingService : Service(), LocationListener {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Tracking",
            NotificationManager.IMPORTANCE_LOW
        )
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .createNotificationChannel(channel)
    }

    @SuppressLint("MissingPermission") // MainActivity checks before starting
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification(_points.value.size))
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 5f, this)
        _isTracking.value = true
        return START_NOT_STICKY
    }

    override fun onLocationChanged(location: Location) {
        _points.value = _points.value + TrackPoint(location.latitude, location.longitude)
        trackFile(this).appendText("${location.latitude},${location.longitude}\n")
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification(_points.value.size))
    }

    // Android 10 and older have no default versions of these, so they must exist.
    override fun onProviderEnabled(provider: String) {}

    override fun onProviderDisabled(provider: String) {}

    @Deprecated("Deprecated in Java")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}

    override fun onDestroy() {
        (getSystemService(Context.LOCATION_SERVICE) as LocationManager).removeUpdates(this)
        _isTracking.value = false
        super.onDestroy()
    }

    private fun buildNotification(points: Int): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pin)
            .setContentTitle(getString(R.string.tracking_active))
            .setContentText(getString(R.string.points_recorded, points))
            .setOngoing(true)
            .build()

    companion object {
        const val CHANNEL_ID = "tracking"
        const val NOTIFICATION_ID = 1

        private val _points = MutableStateFlow<List<TrackPoint>>(emptyList())
        val points: StateFlow<List<TrackPoint>> = _points

        private val _isTracking = MutableStateFlow(false)
        val isTracking: StateFlow<Boolean> = _isTracking

        private fun trackFile(context: Context) = File(context.filesDir, "track.csv")

        fun load(context: Context) {
            val file = trackFile(context)
            if (!file.exists()) return
            _points.value = file.readLines().mapNotNull { line ->
                val parts = line.split(",")
                val lat = parts.getOrNull(0)?.toDoubleOrNull()
                val lon = parts.getOrNull(1)?.toDoubleOrNull()
                if (lat != null && lon != null) TrackPoint(lat, lon) else null
            }
        }

        fun clear(context: Context) {
            trackFile(context).delete()
            _points.value = emptyList()
        }
    }
}
