package com.example.jmd.doubles

import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country
import okio.IOException

class ThrowingRemoteServiceStub : CountryService {
    override suspend fun fetchAll(): List<Country> {
        throw IOException("Boom")
    }
}