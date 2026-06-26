package com.example.jmd.tdd

import com.example.jmd.tdd.model.Country

interface CountryService {

    suspend fun fetchAll(): List<Country>
}