package com.example.travlr.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class UnitSystem {
    METRIC,
    IMPERIAL
}

object UnitPreferences {
    private val UNIT_SYSTEM_KEY = stringPreferencesKey("unit_system")

    fun unitSystemFlow(context: Context): Flow<UnitSystem> {
        return context.dataStore.data.map { preferences ->
            when (preferences[UNIT_SYSTEM_KEY]) {
                "IMPERIAL" -> UnitSystem.IMPERIAL
                else -> UnitSystem.METRIC
            }
        }
    }

    suspend fun setUnitSystem(context: Context, unitSystem: UnitSystem) {
        context.dataStore.edit { preferences ->
            preferences[UNIT_SYSTEM_KEY] = unitSystem.name
        }
    }
}
