package com.example.jmd.tdd.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country
@Dao
interface CountryRoomDao : CountryDao {

    @Query("SELECT * FROM countries")
    override suspend fun getAll(): List<Country>

    @Insert(onConflict = OnConflictStrategy.REPLACE  )
    override suspend fun insertCountries(countries: List<Country>)
}