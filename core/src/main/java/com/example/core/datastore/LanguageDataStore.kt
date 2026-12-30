package com.example.core.datastore

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.localization.AppLanguage
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import java.io.IOException
import javax.inject.Inject

private val Context.languageDataStore by preferencesDataStore(name = "language")

/** Remembers the language of the app's screens. */
class LanguageDataStore @Inject constructor(context: Context) {

    private val dataStore = context.languageDataStore

    /** English until the user selects something else, or if the setting cannot be read. */
    suspend fun load(): AppLanguage = AppLanguage.fromTag(
        dataStore.data
            .catch { e ->
                if (e !is IOException) throw e
                Log.e(TAG, "Language could not be read", e)
                emit(emptyPreferences())
            }
            .first()[LANGUAGE]
    )

    suspend fun save(language: AppLanguage) {
        try {
            dataStore.edit { it[LANGUAGE] = language.tag }
        } catch (e: IOException) {
            // The screens already show the new language; only the next start would not.
            Log.e(TAG, "Language could not be saved", e)
        }
    }

    private companion object {
        const val TAG = "LanguageDataStore"
        val LANGUAGE = stringPreferencesKey("language")
    }
}
