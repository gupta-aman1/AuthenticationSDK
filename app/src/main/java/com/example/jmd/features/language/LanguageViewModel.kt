package com.example.jmd.features.language

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.LanguageDataStore
import com.example.core.localization.AppLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import jakarta.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class LanguageViewModel @Inject constructor(private val store: LanguageDataStore) : ViewModel() {

    private val _language = MutableStateFlow<AppLanguage?>(null)

    /** Null for the moment until the saved choice is read, so the wrong language never flashes up. */
    val language = _language.asStateFlow()

    init {
        viewModelScope.launch { _language.value = store.load() }
    }

    fun select(language: AppLanguage) {
        _language.value = language
        viewModelScope.launch { store.save(language) }
    }
}
