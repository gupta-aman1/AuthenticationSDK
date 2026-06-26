package com.example.core.states

import com.example.core.data.StateDataSource
import com.example.core.model.StateModel

import javax.inject.Inject

class StateRepository @Inject constructor() {

    fun getStates(): List<StateModel>{

        return  StateDataSource.states
    }
}