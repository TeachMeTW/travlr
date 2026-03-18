package com.example.travlr.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.example.travlr.LocalUnitSystem
import com.example.travlr.data.LocationPoint
import com.example.travlr.data.Session
import com.example.travlr.ui.viewmodel.MapViewModel
import com.example.travlr.util.GeoUtils
import com.example.travlr.util.SpeedColorMapper
import com.example.travlr.util.UnitFormatter
import androidx.compose.material.icons.filled.Star
import androidx.lifecycle.viewmodel.compose.viewModel
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Overlay
import org.osmdroid.views.overlay.Polyline

private const val ALL_TRIPS_ID = -1L

private val DARK_TILE_SOURCE = XYTileSource(
    "CartoDB_DarkMatter",
    0, 19, 256, ".png",
    arrayOf(
        "https://a.basemaps.cartocdn.com/dark_all/",
        "https://b.basemaps.cartocdn.com/dark_all/",
        "https://c.basemaps.cartocdn.com/dark_all/"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(viewModel: MapViewModel = viewModel(factory = MapViewModel.Factory)) {
    val context = LocalContext.current

    val sessions by viewModel.sessions.collectAsState(initial = emptyList())
    val currentSessionId by viewModel.currentSessionId.collectAsState()

    // Load points for each session
    val sessionPoints = remember { mutableMapOf<Long, List<GeoPoint>>() }
    val sessionRawPoints = remember { mutableMapOf<Long, List<LocationPoint>>() }
    sessions.forEach { session ->
        val points by viewModel.getPointsBySessionAsc(session.id).collectAsState(initial = emptyList())
        sessionPoints[session.id] = points.map { GeoPoint(it.latitude, it.longitude) }
        sessionRawPoints[session.id] = points
    }

    // Filter state: selected session id, or ALL_TRIPS_ID for all
    var selectedId by remember { mutableStateOf(ALL_TRIPS_ID) }

    // Reset to "All" if selected session was deleted
    if (selectedId != ALL_TRIPS_ID && sessions.none { it.id == selectedId }) {
        selectedId = ALL_TRIPS_ID
    }

    var dropdownExpanded by remember { mutableStateOf(false) }
    var showHeatmap by remember { mutableStateOf(false) }
    var darkMode by remember { mutableStateOf(false) }
    // Step-through replay state: -1 means not stepping (show full route)
    var replayIndex by remember { mutableIntStateOf(-1) }

    val visibleSessions = if (selectedId == ALL_TRIPS_ID) sessions
        else sessions.filter { it.id == selectedId }

    // Configure osmdroid
    DisposableEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
        onDispose { }
    }

    // Reset step-through when trip selection changes
    LaunchedEffect(selectedId) {
        replayIndex = -1
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Map") },
                actions = {
                    if (sessions.isNotEmpty()) {
                        IconButton(
                            onClick = { darkMode = !darkMode },
                            colors = if (darkMode) IconButtonDefaults.iconButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ) else IconButtonDefaults.iconButtonColors()
                        ) {
                            Icon(Icons.Default.Star, contentDescription = "Toggle dark map")
                        }
                        IconButton(
                            onClick = { showHeatmap = !showHeatmap },
                            colors = if (showHeatmap) IconButtonDefaults.iconButtonColors(
                                contentColor = MaterialTheme.colorScheme.primary
                            ) else IconButtonDefaults.iconButtonColors()
                        ) {
                            Icon(Icons.Default.Place, contentDescription = "Toggle heatmap")
                        }
                        Box {
                            val displayText = if (selectedId == ALL_TRIPS_ID) {
                                "All Trips (${sessions.size})"
                            } else {
                                val idx = sessions.indexOfFirst { it.id == selectedId }
                                val session = sessions[idx]
                                formatSessionLabel(idx, session, session.id == currentSessionId)
                            }

                            TextButton(onClick = { dropdownExpanded = true }) {
                                Text(displayText)
                            }

                            DropdownMenu(
                                expanded = dropdownExpanded,
                                onDismissRequest = { dropdownExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("All Trips (${sessions.size})") },
                                    onClick = {
                                        selectedId = ALL_TRIPS_ID
                                        dropdownExpanded = false
                                    }
                                )
                                sessions.forEachIndexed { index, session ->
                                    val isActive = session.id == currentSessionId
                                    DropdownMenuItem(
                                        text = { Text(formatSessionLabel(index, session, isActive)) },
                                        onClick = {
                                            selectedId = session.id
                                            dropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No trips to show yet",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val visiblePoints = visibleSessions.flatMap { session ->
                sessionPoints[session.id] ?: emptyList()
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        MapView(ctx).apply {
                            setTileSource(TileSourceFactory.MAPNIK)
                            setMultiTouchControls(true)
                            controller.setZoom(15.0)
                        }
                    },
                    update = { mapView ->
                        val tileSource = if (darkMode) DARK_TILE_SOURCE else TileSourceFactory.MAPNIK
                        if (mapView.tileProvider.tileSource.name() != tileSource.name()) {
                            mapView.setTileSource(tileSource)
                        }
                        mapView.overlays.clear()

                        sessions.forEachIndexed { index, session ->
                            if (session !in visibleSessions) return@forEachIndexed
                            val allPoints = sessionPoints[session.id] ?: return@forEachIndexed
                            if (allPoints.size < 2) return@forEachIndexed

                            val isActive = session.id == currentSessionId
                            val rawPts = sessionRawPoints[session.id] ?: emptyList()

                            // During replay, only show points up to replayIndex
                            val isStepping = replayIndex >= 0 && session.id == selectedId
                            val points = if (isStepping) {
                                allPoints.take(replayIndex + 1)
                            } else allPoints
                            val strokeW = if (isActive) 12f else 8f

                            if (points.size >= 2 && rawPts.size >= 2) {
                                val speeds = rawPts.map { it.speed }
                                val minSpd = speeds.min()
                                val maxSpd = speeds.max()
                                val limit = if (isStepping) replayIndex + 1 else points.size
                                for (i in 0 until (limit - 1).coerceAtMost(allPoints.size - 1)) {
                                    val segColor = SpeedColorMapper.speedToColor(
                                        rawPts[i].speed, minSpd, maxSpd
                                    )
                                    val segment = Polyline().apply {
                                        setPoints(listOf(allPoints[i], allPoints[i + 1]))
                                        outlinePaint.color = segColor
                                        outlinePaint.strokeWidth = strokeW
                                        outlinePaint.isAntiAlias = true
                                    }
                                    mapView.overlays.add(segment)
                                }
                            }

                            // Start marker
                            val startMarker = Marker(mapView).apply {
                                position = allPoints.first()
                                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                title = "Start"
                                snippet = formatSessionLabel(index, session, false)
                            }
                            mapView.overlays.add(startMarker)

                            // Moving marker during replay
                            if (isStepping && points.isNotEmpty()) {
                                val movingMarker = Marker(mapView).apply {
                                    position = points.last()
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                                    title = "Current"
                                }
                                mapView.overlays.add(movingMarker)
                                if (mapView.zoomLevelDouble < 15.0) {
                                    mapView.controller.setZoom(16.0)
                                }
                                // Offset upward so the point isn't hidden behind bottom UI
                                val target = points.last()
                                val proj = mapView.projection
                                val px = android.graphics.Point()
                                proj.toPixels(target, px)
                                px.y += mapView.height / 4
                                val offset = proj.fromPixels(px.x, px.y) as GeoPoint
                                mapView.controller.animateTo(offset)
                            } else if (!isActive) {
                                val endMarker = Marker(mapView).apply {
                                    position = allPoints.last()
                                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                                    title = "End"
                                    snippet = formatSessionLabel(index, session, false)
                                }
                                mapView.overlays.add(endMarker)
                            }
                        }

                        // Heatmap overlay
                        if (showHeatmap) {
                            val heatmapOverlay = object : Overlay() {
                                override fun draw(canvas: android.graphics.Canvas, mapView: MapView, shadow: Boolean) {
                                    if (shadow) return
                                    val paint = android.graphics.Paint().apply {
                                        isAntiAlias = true
                                        style = android.graphics.Paint.Style.FILL
                                    }
                                    val projection = mapView.projection
                                    val point = android.graphics.Point()
                                    for (session in visibleSessions) {
                                        val pts = sessionPoints[session.id] ?: continue
                                        for (gp in pts) {
                                            projection.toPixels(gp, point)
                                            paint.color = android.graphics.Color.argb(50, 255, 0, 0)
                                            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), 30f, paint)
                                            paint.color = android.graphics.Color.argb(80, 255, 100, 0)
                                            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), 15f, paint)
                                            paint.color = android.graphics.Color.argb(120, 255, 200, 0)
                                            canvas.drawCircle(point.x.toFloat(), point.y.toFloat(), 6f, paint)
                                        }
                                    }
                                }
                            }
                            mapView.overlays.add(heatmapOverlay)
                        }

                        // During step-through, camera follows the marker instead of fitting bounds
                        if (replayIndex < 0) {
                            if (visiblePoints.size >= 2) {
                                val boundingBox = BoundingBox.fromGeoPoints(visiblePoints)
                                mapView.post {
                                    mapView.zoomToBoundingBox(boundingBox, true, 100)
                                }
                            } else if (visiblePoints.size == 1) {
                                mapView.controller.setCenter(visiblePoints.first())
                                mapView.controller.setZoom(15.0)
                            }
                        }

                        mapView.invalidate()
                    }
                )

                // Speed color legend
                SpeedLegend(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 12.dp, top = 12.dp)
                )

                // Trip stats overlay when a single trip is selected
                if (selectedId != ALL_TRIPS_ID) {
                    val session = sessions.firstOrNull { it.id == selectedId }
                    val rawPoints = sessionRawPoints[selectedId] ?: emptyList()
                    if (session != null && rawPoints.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Step-through controls (only for completed trips with 2+ points)
                            val isLive = session.id == currentSessionId
                            if (!isLive && rawPoints.size >= 2) {
                                StepControlBar(
                                    replayIndex = replayIndex,
                                    totalPoints = rawPoints.size,
                                    onPrev = {
                                        if (replayIndex > 0) replayIndex--
                                    },
                                    onNext = {
                                        if (replayIndex < 0) {
                                            replayIndex = 0
                                        } else if (replayIndex < rawPoints.size - 1) {
                                            replayIndex++
                                        }
                                    },
                                    onReset = { replayIndex = -1 }
                                )
                            }
                            TripStatsCard(
                                session = session,
                                points = rawPoints,
                                isActive = isLive
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TripStatsCard(
    session: Session,
    points: List<LocationPoint>,
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val units = LocalUnitSystem.current
    val distance = remember(points) { GeoUtils.totalDistance(points) }
    val topSpeed = remember(points) { points.maxOfOrNull { it.speed } ?: 0f }
    val avgSpeed = remember(points) {
        if (points.isEmpty()) 0f else points.map { it.speed }.average().toFloat()
    }
    val durationMs = if (isActive) {
        System.currentTimeMillis() - session.startTimestamp
    } else {
        (session.endTimestamp ?: session.startTimestamp) - session.startTimestamp
    }

    val context = LocalContext.current
    var startName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(points.firstOrNull()?.id) {
        val first = points.firstOrNull() ?: return@LaunchedEffect
        startName = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            GeoUtils.reverseGeocode(context, first.latitude, first.longitude)
        }
    }

    val altitudes = remember(points, units) { points.map { UnitFormatter.altitudeValue(it.altitude.toFloat(), units) } }
    val speeds = remember(points, units) { points.map { UnitFormatter.speedValue(it.speed, units) } }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        )
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = session.name ?: if (isActive) "Live Trip" else "Trip Stats",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (startName != null) {
                Text(
                    text = startName!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StatItem("Distance", UnitFormatter.formatDistance(distance, units))
                StatItem("Duration", formatDuration(durationMs))
                StatItem("Top Speed", UnitFormatter.formatSpeed(topSpeed, units))
                StatItem("Avg Speed", UnitFormatter.formatSpeed(avgSpeed, units))
            }
            Text(
                text = "${points.size} points",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            if (altitudes.size >= 2) {
                Spacer(modifier = Modifier.height(8.dp))
                LineChart(
                    label = "Elevation",
                    values = altitudes,
                    lineColor = Color(0xFF34A853),
                    unit = UnitFormatter.altitudeUnit(units)
                )
            }
            if (speeds.size >= 2) {
                Spacer(modifier = Modifier.height(8.dp))
                LineChart(
                    label = "Speed",
                    values = speeds,
                    lineColor = Color(0xFF4285F4),
                    unit = " ${UnitFormatter.speedUnit(units)}"
                )
            }
        }
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

@Composable
private fun StepControlBar(
    replayIndex: Int,
    totalPoints: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isStepping = replayIndex >= 0

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onPrev,
                    enabled = isStepping && replayIndex > 0
                ) {
                    Text("Prev")
                }
                TextButton(onClick = onNext, enabled = !isStepping || replayIndex < totalPoints - 1) {
                    Text(if (isStepping) "Next" else "Step")
                }
            }
            if (isStepping) {
                Text(
                    text = "${replayIndex + 1} / $totalPoints",
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(onClick = onReset) {
                    Text("Show All")
                }
            }
        }
    }
}

@Composable
private fun SpeedLegend(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text("Slow", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            modifier = Modifier
                .width(80.dp)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF00E600), // green
                            Color(0xFFFFFF00), // yellow
                            Color(0xFFFF0000)  // red
                        )
                    )
                )
        )
        Text("Fast", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun formatSessionLabel(index: Int, session: Session, isActive: Boolean): String {
    val sdf = java.text.SimpleDateFormat("MMM dd HH:mm", java.util.Locale.getDefault())
    val date = sdf.format(java.util.Date(session.startTimestamp))
    val label = session.name ?: "Trip ${index + 1}"
    return if (isActive) "$label — $date LIVE" else "$label — $date"
}
