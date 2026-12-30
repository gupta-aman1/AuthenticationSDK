package com.example.jmd.features.profile.presentation

import android.util.Log
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewModelScope
import com.example.core.base.BaseViewModel
import com.example.core.localization.UiText
import com.example.core.network.ApiResult
import com.example.jmd.R
import com.example.jmd.features.profile.domain.usecase.GetProfileUseCase
import com.example.jmd.features.profile.domain.usecase.RefreshProfileUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val getProfileUseCase: GetProfileUseCase,
    private val refreshProfileUseCase: RefreshProfileUseCase
) : BaseViewModel() {

    private companion object {
        const val TAG = "ProfileViewModel"
    }

    private val _state = mutableStateOf(ProfileState())
    val state: State<ProfileState> = _state

    init {
        observeProfile()
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Refresh -> {
                refreshProfile()
            }
        }
    }

    private fun observeProfile() {
        getProfileUseCase().onEach { result ->
            when (result) {
                is ApiResult.Loading -> {
                    _state.value = _state.value.copy(isLoading = true)
                }
                is ApiResult.Success -> {
                    _state.value = _state.value.copy(
                        isLoading = false,
                        profile = result.data,
                        error = null
                    )
                }
                is ApiResult.Error -> {
                    showLoadError(result)
                }
            }
        }.launchIn(viewModelScope)
    }

    private fun showLoadError(result: ApiResult.Error) {
        Log.e(TAG, "Profile load failed: ${result.message}")
        _state.value = _state.value.copy(
            isLoading = false,
            error = UiText(R.string.profile_error_load)
        )
    }

    private fun refreshProfile() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val result = refreshProfileUseCase()
            if (result is ApiResult.Error) {
                showLoadError(result)
            }
            // Success is handled by observeProfile() Flow
        }
    }
}
