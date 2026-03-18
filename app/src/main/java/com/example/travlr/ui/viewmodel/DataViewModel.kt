package com.example.travlr.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.travlr.TravlrApplication
import com.example.travlr.data.LocationPoint
import com.example.travlr.data.Session
import com.example.travlr.service.LocationTrackingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class DataViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as TravlrApplication).database.locationPointDao()
    private val sessionDao = (application as TravlrApplication).database.sessionDao()

    val sessions = sessionDao.getAllSessions()
    val unsortedPoints = dao.getUnsortedPoints()
    val totalPoints: Flow<Int> = dao.getTotalCount()
    val currentSessionId: StateFlow<Long?> = LocationTrackingService.currentSessionId

    fun getPointsBySession(sessionId: Long): Flow<List<LocationPoint>> =
        dao.getPointsBySession(sessionId)

    fun insertPoint(point: LocationPoint) {
        viewModelScope.launch { dao.insert(point) }
    }

    fun deletePointById(id: Long) {
        viewModelScope.launch { dao.deleteById(id) }
    }

    fun deleteUnsorted() {
        viewModelScope.launch { dao.deleteUnsorted() }
    }

    fun deleteSession(id: Long) {
        viewModelScope.launch { sessionDao.deleteById(id) }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            sessionDao.deleteAll()
            dao.deleteUnsorted()
        }
    }

    fun renameSession(id: Long, name: String?) {
        viewModelScope.launch { sessionDao.updateName(id, name) }
    }

    fun exportSessionAsGpx(context: android.content.Context, session: Session) {
        viewModelScope.launch {
            val points = withContext(Dispatchers.IO) {
                dao.getPointsBySessionAscOnce(session.id)
            }
            if (points.isEmpty()) return@launch

            val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val tripName = session.name ?: "Trip ${isoFmt.format(Date(session.startTimestamp))}"

            val gpx = buildString {
                appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
                appendLine("""<gpx version="1.1" creator="Travlr" xmlns="http://www.topografix.com/GPX/1/1">""")
                appendLine("  <trk>")
                appendLine("    <name>${escapeXml(tripName)}</name>")
                appendLine("    <trkseg>")
                for (point in points) {
                    appendLine("""      <trkpt lat="${point.latitude}" lon="${point.longitude}">""")
                    appendLine("        <ele>${point.altitude}</ele>")
                    appendLine("        <time>${isoFmt.format(Date(point.timestamp))}</time>")
                    if (point.speed > 0f) {
                        appendLine("        <speed>${point.speed}</speed>")
                    }
                    appendLine("      </trkpt>")
                }
                appendLine("    </trkseg>")
                appendLine("  </trk>")
                appendLine("</gpx>")
            }

            withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "gpx_exports")
                dir.mkdirs()
                val fileName = (session.name ?: "trip_${session.id}")
                    .replace(Regex("[^a-zA-Z0-9_-]"), "_")
                val file = File(dir, "$fileName.gpx")
                file.writeText(gpx)

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/gpx+xml"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Export GPX"))
            }
        }
    }

    private fun escapeXml(text: String): String {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TravlrApplication
                return DataViewModel(app) as T
            }
        }
    }
}
