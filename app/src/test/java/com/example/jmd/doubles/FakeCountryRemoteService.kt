package com.example.jmd.doubles

import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country

class FakeCountryRemoteService( seed : List<Country> =emptyList()): CountryService {


    private val backing = seed.toMutableList()

    override suspend fun fetchAll(): List<Country> {
        return backing
    }


    suspend fun enque (country: Country){
        backing+=country
    }
}