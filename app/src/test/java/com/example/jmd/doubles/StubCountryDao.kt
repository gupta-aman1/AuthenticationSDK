package com.example.jmd.doubles

import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country

class StubCountryDao : CountryDao{

    private val countries = mutableListOf(
    Country("India","left"),
    Country("USA","right"),
    Country("UK","left")
    )
    override suspend fun getAll(): List<Country> {
        return countries
    }

    override suspend fun insertCountries(countries: List<Country>) {
        this.countries.addAll(countries)
    }

    fun clear(){
        countries.clear()
    }


}