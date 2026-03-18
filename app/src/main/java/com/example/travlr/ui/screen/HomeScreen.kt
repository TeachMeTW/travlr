package com.example.travlr.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travlr.LocalUnitSystem
import com.example.travlr.service.LocationTrackingService
import com.example.travlr.ui.viewmodel.HomeViewModel
import com.example.travlr.util.UnitFormatter
import com.example.travlr.util.UnitPreferences
import com.example.travlr.util.UnitSystem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)) {
    val context = LocalContext.current

    val isTracking by viewModel.isTracking.collectAsState()
    val isIdle by viewModel.isIdle.collectAsState()
    val trackingStartTime by viewModel.trackingStartTime.collectAsState()
    val currentSessionId by viewModel.currentSessionId.collectAsState()
    val totalPoints by viewModel.totalPoints.collectAsState(initial = 0)
    val latestPoint by viewModel.latestPoint.collectAsState(initial = null)

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isTracking, trackingStartTime) {
        if (isTracking && trackingStartTime != null) {
            while (true) {
                elapsedSeconds = (System.currentTimeMillis() - trackingStartTime!!) / 1000
                delay(1000L)
            }
        } else {
            elapsedSeconds = 0L
        }
    }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= 33) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        hasLocationPermission = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
    }

    val backgroundLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val units = LocalUnitSystem.current
    val scope = rememberCoroutineScope()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Travlr") },
                actions = {
                    TextButton(onClick = {
                        scope.launch {
                            val newUnit = if (units == UnitSystem.METRIC) UnitSystem.IMPERIAL else UnitSystem.METRIC
                            UnitPreferences.setUnitSystem(context, newUnit)
                        }
                    }) {
                        Text(if (units == UnitSystem.METRIC) "km" else "mi")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = when {
                                !isTracking -> "Tracking Off"
                                isIdle -> "Idle"
                                else -> "Tracking Active"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (isTracking) {
                            Text(
                                text = if (isIdle) "Waiting for movement"
                                else formatDuration(elapsedSeconds),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = isTracking,
                        onCheckedChange = { shouldTrack ->
                            if (shouldTrack) {
                                if (!hasLocationPermission) {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                    return@Switch
                                }
                                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= 33) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                    return@Switch
                                }
                                LocationTrackingService.start(context)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    val hasBg = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_BACKGROUND_LOCATION
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!hasBg) {
                                        backgroundLocationLauncher.launch(
                                            Manifest.permission.ACCESS_BACKGROUND_LOCATION
                                        )
                                    }
                                }
                            } else {
                                LocationTrackingService.stop(context)
                            }
                        }
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Points Collected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("$totalPoints", style = MaterialTheme.typography.headlineMedium)
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Last Known Location", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val point = latestPoint
                    if (point != null) {
                        Text("%.6f, %.6f".format(point.latitude, point.longitude), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Accuracy: %.1f m  |  Speed: %s".format(point.accuracy, UnitFormatter.formatSpeed(point.speed, units)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("No data yet", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Current Session", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val sid = currentSessionId
                    if (sid != null) {
                        val sessionPoints by viewModel.getSessionPointCount(sid).collectAsState(initial = 0)
                        Text("$sessionPoints points this session", style = MaterialTheme.typography.bodyLarge)
                    } else {
                        Text("No active session", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            val sessions by viewModel.sessions.collectAsState(initial = emptyList())
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Sessions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${sessions.size}", style = MaterialTheme.typography.headlineMedium)
                }
            }
        }
    }
}

private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return "%02d:%02d:%02d".format(hours, minutes, seconds)
}
