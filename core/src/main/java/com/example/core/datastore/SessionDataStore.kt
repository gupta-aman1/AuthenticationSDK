package com.example.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import jakarta.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sessionDataStore by preferencesDataStore(
    name = "session"
)

class SessionDataStore @Inject constructor(
    context: Context
) {

    private val dataStore = context.sessionDataStore

    companion object {
        val TOKEN = stringPreferencesKey("token")
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
    }

    suspend fun saveSession(token: String) {
        dataStore.edit { prefs ->
            prefs[TOKEN] = token
            prefs[IS_LOGGED_IN] = true
        }
    }

    val isLoggedIn: Flow<Boolean> =
        dataStore.data.map { prefs ->
            prefs[IS_LOGGED_IN] ?: false
        }

    val token: Flow<String?> =
        dataStore.data.map { prefs ->
            prefs[TOKEN]
        }
}
