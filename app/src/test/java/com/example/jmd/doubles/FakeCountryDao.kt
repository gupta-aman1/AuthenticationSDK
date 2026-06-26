package com.example.jmd.doubles

import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country

class FakeCountryDao(seed : List<Country> =emptyList()): CountryDao {

    private val backing = seed.toMutableList()


    override suspend fun getAll(): List<Country> {

        return backing
    }



    override suspend fun insertCountries(countries: List<Country>) {
        backing.addAll(countries)
    }


    fun clear(){
        backing.clear()
    }


    suspend fun insert(country: Country){    // test helper

        backing+=country
    }

}