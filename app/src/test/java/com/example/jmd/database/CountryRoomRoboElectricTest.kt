package com.example.jmd.database

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country
import junit.framework.TestCase.assertEquals
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CountryRoomDaoTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()  // to run in sncynchronus manner

    private lateinit var database: AppDatabase
    private lateinit var countryDao: CountryDao

    @Before
    fun setup() {

        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()

        countryDao = database.countryDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertCountry_expectedSingleValue() = runTest {

        val countries = listOf(
            Country(
                name = "India",
                driveSide = "left"
            )
        )

        countryDao.insertCountries(countries)

        val result = countryDao.getAll()

        assertEquals(1, result.size)
        assertEquals("India", result[0].name)
        assertEquals("left", result[0].driveSide)
    }
}