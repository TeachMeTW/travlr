package com.example.travlr.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.example.travlr.MainActivity
import com.example.travlr.R
import com.example.travlr.TravlrApplication
import com.example.travlr.data.LocationPoint
import com.example.travlr.data.LocationPointDao
import com.example.travlr.data.Session
import com.example.travlr.data.SessionDao
import com.example.travlr.util.AppLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class LocationTrackingService : LifecycleService() {

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "travlr_tracking_channel"
        private const val NOTIFICATION_ID = 1
        private const val TAG = "LocService"
        private const val ACTIVE_INTERVAL_MS = 10_000L   // 10s when moving
        private const val IDLE_INTERVAL_MS = 60_000L      // 60s when idle (displacement check)
        private const val DEDUP_TOLERANCE_M = 5f           // skip points within 5m of last
        private const val MAX_ACCURACY_M = 25f             // reject fixes worse than 25m

        private val _isTracking = MutableStateFlow(false)
        val isTracking: StateFlow<Boolean> = _isTracking.asStateFlow()

        private val _isIdle = MutableStateFlow(false)
        val isIdle: StateFlow<Boolean> = _isIdle.asStateFlow()

        private val _trackingStartTime = MutableStateFlow<Long?>(null)
        val trackingStartTime: StateFlow<Long?> = _trackingStartTime.asStateFlow()

        private val _currentSessionId = MutableStateFlow<Long?>(null)
        val currentSessionId: StateFlow<Long?> = _currentSessionId.asStateFlow()

        fun start(context: Context) {
            AppLogger.i(TAG, "start() called")
            val intent = Intent(context, LocationTrackingService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            AppLogger.i(TAG, "stop() called")
            context.stopService(Intent(context, LocationTrackingService::class.java))
        }
    }

    private lateinit var locationManager: LocationManager
    private lateinit var dao: LocationPointDao
    private lateinit var sessionDao: SessionDao
    private lateinit var motionDetector: MotionDetector

    private var sessionId: Long? = null
    private var lastLocation: Location? = null
    private var motionObserverJob: Job? = null
    private var isCurrentlyIdle = false

    // Stored when going idle so it can be the first point of the next session
    private var idlePoint: LocationPoint? = null

    private val locationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            handleLocation(location)
        }

        override fun onLocationChanged(locations: MutableList<Location>) {
            locations.lastOrNull()?.let { handleLocation(it) }
        }

        @Deprecated("Deprecated in API")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
            AppLogger.d(TAG, "Provider status changed: $provider -> $status")
        }

        override fun onProviderEnabled(provider: String) {
            AppLogger.i(TAG, "Provider enabled: $provider")
        }

        override fun onProviderDisabled(provider: String) {
            AppLogger.w(TAG, "Provider disabled: $provider")
        }
    }

    private fun handleLocation(location: Location) {
        AppLogger.d(TAG, "GPS fix: lat=%.6f lon=%.6f acc=%.1fm spd=%.1fm/s provider=%s".format(
            location.latitude, location.longitude, location.accuracy, location.speed, location.provider
        ))

        // Reject inaccurate fixes (WiFi/cell can be 100m+)
        if (location.accuracy > MAX_ACCURACY_M) {
            AppLogger.d(TAG, "Rejected: accuracy %.1fm > %.0fm threshold".format(location.accuracy, MAX_ACCURACY_M))
            return
        }

        lastLocation = location

        // Check GPS displacement (works on emulator where accelerometer is constant)
        val displacementTriggered = motionDetector.onGpsLocationReceived(location)
        if (displacementTriggered) {
            AppLogger.i(TAG, "Displacement triggered wake from idle — skipping this fix")
            return
        }

        // Only record points when in active (moving) mode
        if (isCurrentlyIdle) {
            AppLogger.d(TAG, "Skipping point: currently idle")
            return
        }

        val sid = sessionId
        if (sid == null) {
            AppLogger.w(TAG, "Skipping point: sessionId is null (not ready yet)")
            return
        }

        val point = LocationPoint(
            latitude = location.latitude,
            longitude = location.longitude,
            altitude = location.altitude,
            speed = location.speed,
            accuracy = location.accuracy,
            timestamp = location.time,
            sessionId = sid
        )
        lifecycleScope.launch {
            try {
                if (!isDuplicate(point)) {
                    dao.insert(point)
                    AppLogger.i(TAG, "Point recorded: session=$sid")
                } else {
                    AppLogger.d(TAG, "Point deduplicated (<${DEDUP_TOLERANCE_M}m from last)")
                }
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to insert point: ${e.message}")
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        AppLogger.i(TAG, "onCreate")

        val db = (application as TravlrApplication).database
        dao = db.locationPointDao()
        sessionDao = db.sessionDao()
        locationManager = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        motionDetector = MotionDetector(this)

        // Log available providers
        val providers = locationManager.allProviders
        AppLogger.i(TAG, "Available location providers: $providers")
        for (p in providers) {
            AppLogger.i(TAG, "  $p enabled=${locationManager.isProviderEnabled(p)}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        AppLogger.i(TAG, "onStartCommand")

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification("Tracking your location"))

        val now = System.currentTimeMillis()

        _isTracking.value = true
        _isIdle.value = false
        _trackingStartTime.value = now
        isCurrentlyIdle = false

        // Create session in background
        lifecycleScope.launch {
            sessionId = sessionDao.insert(Session(startTimestamp = now))
            _currentSessionId.value = sessionId
            AppLogger.i(TAG, "Session created: id=$sessionId")
        }

        // Start GPS immediately
        startLocationUpdates(ACTIVE_INTERVAL_MS)

        motionDetector.start()
        observeMotionState()

        return START_STICKY
    }

    override fun onDestroy() {
        AppLogger.i(TAG, "onDestroy")
        motionObserverJob?.cancel()
        motionDetector.stop()
        try {
            locationManager.removeUpdates(locationListener)
        } catch (e: Exception) {
            AppLogger.e(TAG, "Error removing location updates: ${e.message}")
        }
        val sid = sessionId
        if (sid != null) {
            CoroutineScope(Dispatchers.IO).launch {
                sessionDao.endSession(sid, System.currentTimeMillis())
            }
        }
        _isTracking.value = false
        _isIdle.value = false
        _trackingStartTime.value = null
        _currentSessionId.value = null
        sessionId = null
        idlePoint = null
        lastLocation = null
        super.onDestroy()
    }

    private fun observeMotionState() {
        motionObserverJob = lifecycleScope.launch {
            motionDetector.isMoving.collect { moving ->
                if (!moving && !isCurrentlyIdle) {
                    transitionToIdle()
                } else if (moving && isCurrentlyIdle) {
                    transitionToActive()
                }
            }
        }
    }

    private suspend fun transitionToIdle() {
        AppLogger.i(TAG, "-> IDLE: ending session $sessionId")
        isCurrentlyIdle = true
        _isIdle.value = true

        // End current session
        val sid = sessionId
        if (sid != null) {
            sessionDao.endSession(sid, System.currentTimeMillis())
        }
        sessionId = null
        _currentSessionId.value = null

        // Save last location as the idle anchor point
        lastLocation?.let { loc ->
            idlePoint = LocationPoint(
                latitude = loc.latitude,
                longitude = loc.longitude,
                altitude = loc.altitude,
                speed = 0f,
                accuracy = loc.accuracy,
                timestamp = loc.time,
                sessionId = null // will be assigned to the new session
            )
            motionDetector.setIdleLocation(loc)
        }

        // Switch to low-frequency GPS for displacement detection
        try {
            locationManager.removeUpdates(locationListener)
        } catch (_: Exception) {}
        startLocationUpdates(IDLE_INTERVAL_MS)
        updateNotification("Idle — waiting for movement")
    }

    private suspend fun transitionToActive() {
        AppLogger.i(TAG, "-> ACTIVE: creating new session")
        isCurrentlyIdle = false
        _isIdle.value = false

        // Create new session
        val now = System.currentTimeMillis()
        val newSessionId = sessionDao.insert(Session(startTimestamp = now))
        sessionId = newSessionId
        _currentSessionId.value = newSessionId
        AppLogger.i(TAG, "New session created: id=$newSessionId")

        // Insert the idle anchor point as the first point of this new session
        idlePoint?.let { point ->
            try {
                dao.insert(point.copy(sessionId = newSessionId))
                AppLogger.d(TAG, "Idle anchor point inserted into session $newSessionId")
            } catch (e: Exception) {
                AppLogger.e(TAG, "Failed to insert idle anchor point: ${e.message}")
            }
        }
        idlePoint = null

        // Switch back to high-frequency GPS
        try {
            locationManager.removeUpdates(locationListener)
        } catch (_: Exception) {}
        startLocationUpdates(ACTIVE_INTERVAL_MS)
        updateNotification("Tracking your location")
    }

    private suspend fun isDuplicate(point: LocationPoint): Boolean {
        val last = if (point.sessionId != null) {
            dao.getLastPointInSession(point.sessionId)
        } else {
            dao.getLastUnsortedPoint()
        } ?: return false

        val results = FloatArray(1)
        Location.distanceBetween(
            last.latitude, last.longitude,
            point.latitude, point.longitude,
            results
        )
        return results[0] < DEDUP_TOLERANCE_M
    }

    @SuppressLint("MissingPermission")
    private fun startLocationUpdates(intervalMs: Long) {
        AppLogger.i(TAG, "Requesting location updates (interval=${intervalMs}ms)")

        try {
            // Request from all available providers for maximum reliability
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER,
                LocationManager.PASSIVE_PROVIDER,
                "fused" // available on most modern devices
            )
            for (provider in providers) {
                try {
                    if (locationManager.allProviders.contains(provider) &&
                        locationManager.isProviderEnabled(provider)) {
                        locationManager.requestLocationUpdates(
                            provider,
                            intervalMs,
                            0f, // no minimum distance
                            locationListener
                        )
                        AppLogger.i(TAG, "$provider registered (interval=${intervalMs}ms)")
                    }
                } catch (e: Exception) {
                    AppLogger.w(TAG, "$provider failed: ${e.message}")
                }
            }

            // Seed with best last known location so we don't wait for first fix
            var bestLast: Location? = null
            for (provider in locationManager.allProviders) {
                try {
                    val loc = locationManager.getLastKnownLocation(provider)
                    if (loc != null) {
                        if (bestLast == null || loc.accuracy < bestLast.accuracy) {
                            bestLast = loc
                        }
                    }
                } catch (_: SecurityException) {}
            }
            if (bestLast != null) {
                AppLogger.i(TAG, "Seeding from lastKnown: lat=%.6f lon=%.6f acc=%.1fm provider=%s age=%ds".format(
                    bestLast.latitude, bestLast.longitude, bestLast.accuracy, bestLast.provider,
                    (System.currentTimeMillis() - bestLast.time) / 1000
                ))
                handleLocation(bestLast)
            } else {
                AppLogger.w(TAG, "No lastKnownLocation available from any provider")
            }
        } catch (e: SecurityException) {
            AppLogger.e(TAG, "SecurityException: ${e.message}")
            stopSelf()
        } catch (e: Exception) {
            AppLogger.e(TAG, "Exception starting updates: ${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NOTIFICATION_CHANNEL_ID,
                "Location Tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Travlr is tracking your location"
            }
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setContentTitle("Travlr")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun updateNotification(text: String) {
        val notification = buildNotification(text)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }
}
