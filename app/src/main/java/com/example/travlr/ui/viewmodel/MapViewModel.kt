package com.example.travlr.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.travlr.TravlrApplication
import com.example.travlr.data.LocationPoint
import com.example.travlr.service.LocationTrackingService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as TravlrApplication).database.locationPointDao()
    private val sessionDao = (application as TravlrApplication).database.sessionDao()

    val sessions = sessionDao.getAllSessions()
    val currentSessionId: StateFlow<Long?> = LocationTrackingService.currentSessionId

    fun getPointsBySessionAsc(sessionId: Long): Flow<List<LocationPoint>> =
        dao.getPointsBySessionAsc(sessionId)

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TravlrApplication
                return MapViewModel(app) as T
            }
        }
    }
}
