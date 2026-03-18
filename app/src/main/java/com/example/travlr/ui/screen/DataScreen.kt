package com.example.travlr.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travlr.LocalUnitSystem
import com.example.travlr.data.LocationPoint
import com.example.travlr.data.Session
import com.example.travlr.ui.viewmodel.DataViewModel
import com.example.travlr.util.UnitFormatter
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DataScreen(viewModel: DataViewModel = viewModel(factory = DataViewModel.Factory)) {
    val context = LocalContext.current

    val sessions by viewModel.sessions.collectAsState(initial = emptyList())
    val unsortedPoints by viewModel.unsortedPoints.collectAsState(initial = emptyList())
    val totalPoints by viewModel.totalPoints.collectAsState(initial = 0)
    val currentSessionId by viewModel.currentSessionId.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    val hasLocationPermission = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Data")
                        Text(
                            text = "$totalPoints points across ${sessions.size} sessions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (totalPoints > 0) {
                        IconButton(onClick = { showDeleteAllDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete all")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (hasLocationPermission) {
                    SmallFloatingActionButton(
                        onClick = {
                            val client = LocationServices.getFusedLocationProviderClient(context)
                            try {
                                client.getCurrentLocation(
                                    Priority.PRIORITY_HIGH_ACCURACY, null
                                ).addOnSuccessListener { location ->
                                    if (location != null) {
                                        viewModel.insertPoint(
                                            LocationPoint(
                                                latitude = location.latitude,
                                                longitude = location.longitude,
                                                altitude = location.altitude,
                                                speed = location.speed,
                                                accuracy = location.accuracy,
                                                timestamp = location.time,
                                                sessionId = currentSessionId
                                            )
                                        )
                                    }
                                }
                            } catch (_: SecurityException) { }
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "Add current location")
                    }
                }
                FloatingActionButton(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Add manual point")
                }
            }
        }
    ) { innerPadding ->
        val isEmpty = sessions.isEmpty() && unsortedPoints.isEmpty()
        if (isEmpty) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("No data yet", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Start tracking or add a point manually", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val expandedSessions = remember { mutableStateMapOf<Long, Boolean>() }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp, top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sessions.forEach { session ->
                    val isActive = session.id == currentSessionId
                    val isExpanded = expandedSessions[session.id] ?: false

                    item(key = "session_${session.id}") {
                        SessionHeader(
                            session = session,
                            isActive = isActive,
                            isExpanded = isExpanded,
                            onToggle = { expandedSessions[session.id] = !isExpanded },
                            onDelete = { viewModel.deleteSession(session.id) },
                            onRename = { newName -> viewModel.renameSession(session.id, newName.ifBlank { null }) },
                            onExport = { viewModel.exportSessionAsGpx(context, session) }
                        )
                    }

                    if (isExpanded) {
                        item(key = "session_points_${session.id}") {
                            SessionPointsList(
                                sessionId = session.id,
                                viewModel = viewModel,
                                onDeletePoint = { id -> viewModel.deletePointById(id) }
                            )
                        }
                    }
                }

                if (unsortedPoints.isNotEmpty()) {
                    val unsortedExpanded = expandedSessions[-1L] ?: false

                    item(key = "unsorted_header") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedSessions[-1L] = !unsortedExpanded },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Manual Points", style = MaterialTheme.typography.titleSmall)
                                    Text("${unsortedPoints.size} points", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f))
                                }
                                Row {
                                    IconButton(onClick = { viewModel.deleteUnsorted() }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete manual points", tint = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f))
                                    }
                                    Icon(
                                        if (unsortedExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Toggle",
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (unsortedExpanded) {
                        items(unsortedPoints, key = { it.id }) { point ->
                            PointCard(point = point, onDelete = { viewModel.deletePointById(point.id) })
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPointDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { lat, lng ->
                viewModel.insertPoint(
                    LocationPoint(
                        latitude = lat, longitude = lng, altitude = 0.0,
                        speed = 0f, accuracy = 0f,
                        timestamp = System.currentTimeMillis(),
                        sessionId = currentSessionId
                    )
                )
                showAddDialog = false
            }
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete everything?") },
            text = { Text("This will permanently delete all sessions and all $totalPoints points.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteAllData()
                    showDeleteAllDialog = false
                }) {
                    Text("Delete All", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SessionHeader(
    session: Session,
    isActive: Boolean,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onRename: (String) -> Unit,
    onExport: () -> Unit
) {
    var showRenameDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        colors = if (isActive) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text = session.name ?: formatDate(session.startTimestamp), style = MaterialTheme.typography.titleSmall)
                    if (isActive) {
                        Text("LIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                if (session.name != null) {
                    Text(formatDate(session.startTimestamp), style = MaterialTheme.typography.bodySmall, color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(formatTimeRange(session.startTimestamp, session.endTimestamp), style = MaterialTheme.typography.bodySmall, color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                if (session.endTimestamp != null) {
                    val durationSec = (session.endTimestamp - session.startTimestamp) / 1000
                    Text(formatDuration(durationSec), style = MaterialTheme.typography.labelSmall, color = if (isActive) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { showRenameDialog = true }) { Icon(Icons.Default.Edit, contentDescription = "Rename trip", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                IconButton(onClick = onExport) { Icon(Icons.Default.Share, contentDescription = "Export GPX", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                if (!isActive) { IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete session", tint = MaterialTheme.colorScheme.onSurfaceVariant) } }
                Icon(if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, contentDescription = "Toggle")
            }
        }
    }

    if (showRenameDialog) {
        RenameDialog(
            currentName = session.name ?: "",
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName -> onRename(newName); showRenameDialog = false }
        )
    }
}

@Composable
private fun RenameDialog(currentName: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var nameText by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Trip") },
        text = { OutlinedTextField(value = nameText, onValueChange = { nameText = it }, label = { Text("Trip name") }, placeholder = { Text("e.g. Morning run") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onConfirm(nameText) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SessionPointsList(
    sessionId: Long,
    viewModel: DataViewModel,
    onDeletePoint: (Long) -> Unit
) {
    val points by viewModel.getPointsBySession(sessionId).collectAsState(initial = emptyList())
    var visibleCount by remember { mutableIntStateOf(PAGE_SIZE) }
    LaunchedEffect(sessionId) { visibleCount = PAGE_SIZE }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (points.isEmpty()) {
            Text("No points in this session yet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp))
        } else {
            val showing = points.take(visibleCount)
            showing.forEach { point ->
                PointCard(point = point, onDelete = { onDeletePoint(point.id) })
            }
            if (visibleCount < points.size) {
                TextButton(onClick = { visibleCount += PAGE_SIZE }, modifier = Modifier.fillMaxWidth()) {
                    Text("Show more (${points.size - visibleCount} remaining)")
                }
            }
        }
    }
}

private const val PAGE_SIZE = 50

@Composable
private fun PointCard(point: LocationPoint, onDelete: () -> Unit) {
    val units = LocalUnitSystem.current
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("%.6f, %.6f".format(point.latitude, point.longitude), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (point.altitude != 0.0) { Text(UnitFormatter.formatAltitude(point.altitude, units), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (point.speed > 0f) { Text(UnitFormatter.formatSpeed(point.speed, units), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (point.accuracy > 0f) { Text("±%.0fm".format(point.accuracy), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                Text(formatTime(point.timestamp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete point", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun AddPointDialog(onDismiss: () -> Unit, onConfirm: (lat: Double, lng: Double) -> Unit) {
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Point") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = latText, onValueChange = { latText = it; error = null }, label = { Text("Latitude") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = lngText, onValueChange = { lngText = it; error = null }, label = { Text("Longitude") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (error != null) { Text(error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val lat = latText.toDoubleOrNull(); val lng = lngText.toDoubleOrNull()
                when {
                    lat == null || lng == null -> error = "Enter valid numbers"
                    lat < -90 || lat > 90 -> error = "Latitude must be between -90 and 90"
                    lng < -180 || lng > 180 -> error = "Longitude must be between -180 and 180"
                    else -> onConfirm(lat, lng)
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun formatDate(epochMillis: Long): String = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(epochMillis))
private fun formatTimeRange(start: Long, end: Long?): String {
    val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    return if (end != null) "${timeFmt.format(Date(start))} – ${timeFmt.format(Date(end))}" else "${timeFmt.format(Date(start))} – ongoing"
}
private fun formatTime(epochMillis: Long): String = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(epochMillis))
private fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600; val minutes = (totalSeconds % 3600) / 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
