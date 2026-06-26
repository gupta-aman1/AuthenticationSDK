package com.example.jmd.tdd

import com.example.jmd.tdd.model.Country

interface CountryDao {
    suspend fun getAll(): List<Country>
    suspend fun insertCountries(countries: List<Country>)
}