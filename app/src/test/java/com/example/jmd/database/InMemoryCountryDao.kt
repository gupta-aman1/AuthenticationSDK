package com.example.jmd.database

import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country

class InMemoryCountryDao : CountryDao {

    private val countriesMap = mutableMapOf<String, Country>()

    override suspend fun getAll(): List<Country> {
        return countriesMap.values.toList()
    }

    override suspend fun insertCountries(countries: List<Country>) {

        countries.forEach {
            country -> countriesMap[country.name] = country
        }
    }



}