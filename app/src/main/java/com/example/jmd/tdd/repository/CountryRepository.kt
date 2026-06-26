package com.example.jmd.tdd.repository

import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.CountryFilter
import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country

class CountryRepository(
    val dataSource: CountryDao,
    val remoteDataSorce: CountryService
) {

    suspend fun getAll() : List<Country>
    {
            val local = dataSource.getAll()
            if (local.isNotEmpty()) return local

        try {
            val remote = remoteDataSorce.fetchAll()
            dataSource.insertCountries(remote)
            return remote
        }
        catch (e: Exception)
        {
            return local
        }
    }

    suspend fun getListByDriveSide(side: String): List<Country>{

        return CountryFilter.filterByDriveSide(dataSource.getAll(),side)
    }
}