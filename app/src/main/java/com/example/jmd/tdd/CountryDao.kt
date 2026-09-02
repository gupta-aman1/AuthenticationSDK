package com.example.jmd.tdd

import com.example.jmd.tdd.model.Country
import kotlinx.coroutines.runBlocking

interface CountryDao {
    suspend fun getAll(): List<Country>
    suspend fun insertCountries(countries: List<Country>)
}



class CountryImplementation : CountryDao{
    override suspend fun getAll(): List<Country> {

        return listOf(Country("India","left"))
    }

    override suspend fun insertCountries(countries: List<Country>) {
    }

    fun getData(){

    }

}


fun main(){

    val country = CountryImplementation()

    runBlocking {
        country.getAll()
    }


}