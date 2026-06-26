package com.example.jmd.doubles

import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country

class StubCountryRemoteService: CountryService {

    override suspend fun fetchAll(): List<Country> {

        return listOf(
            Country("Japan","left"),
            Country("Canada","right"),
        )
    }
}