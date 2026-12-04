package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "empire_tycoon_prefs")

class TutorialPreferences(private val context: Context) {
    private val HAS_SEEN_TUTORIAL = booleanPreferencesKey("has_seen_tutorial")

    val hasSeenTutorial: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[HAS_SEEN_TUTORIAL] ?: false
    }

    suspend fun setTutorialSeen(seen: Boolean = true) {
        context.dataStore.edit { prefs ->
            prefs[HAS_SEEN_TUTORIAL] = seen
        }
    }
}
