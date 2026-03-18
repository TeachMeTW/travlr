package com.example.travlr.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.travlr.TravlrApplication
import com.example.travlr.ui.screen.WrappedStats
import com.example.travlr.ui.screen.computeWrappedStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class WrappedViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as TravlrApplication).database.locationPointDao()
    private val sessionDao = (application as TravlrApplication).database.sessionDao()

    private val _stats = MutableStateFlow<WrappedStats?>(null)
    val stats: StateFlow<WrappedStats?> = _stats.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    val totalPoints: Flow<Int> = dao.getTotalCount()

    fun refreshStats(context: Context) {
        viewModelScope.launch {
            _isLoading.value = true
            _stats.value = computeWrappedStats(context, dao, sessionDao)
            _isLoading.value = false
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TravlrApplication
                return WrappedViewModel(app) as T
            }
        }
    }
}
