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

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as TravlrApplication).database.locationPointDao()
    private val sessionDao = (application as TravlrApplication).database.sessionDao()

    val isTracking: StateFlow<Boolean> = LocationTrackingService.isTracking
    val isIdle: StateFlow<Boolean> = LocationTrackingService.isIdle
    val trackingStartTime: StateFlow<Long?> = LocationTrackingService.trackingStartTime
    val currentSessionId: StateFlow<Long?> = LocationTrackingService.currentSessionId

    val totalPoints: Flow<Int> = dao.getTotalCount()
    val latestPoint: Flow<LocationPoint?> = dao.getLatestPoint()
    val sessions = sessionDao.getAllSessions()

    fun getSessionPointCount(sessionId: Long): Flow<Int> = sessionDao.getPointCount(sessionId)

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TravlrApplication
                return HomeViewModel(app) as T
            }
        }
    }
}
