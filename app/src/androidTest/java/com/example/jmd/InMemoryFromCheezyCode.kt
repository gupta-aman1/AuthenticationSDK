package com.example.jmd

import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.jmd.database.entity.AppDatabase
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country
import kotlinx.coroutines.test.runTest
import org.junit.Assert
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InMemoryFromCheezyCode {


    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()
    private lateinit var countryDao: CountryDao
    private lateinit var database: AppDatabase



    @Before
    fun setUp(){
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).allowMainThreadQueries().build()

        countryDao = database.countryDao()

    }



    @Test
    fun insertcountryexpectedsinglevalue()
    {
        runTest {

            val country = listOf(Country("India", "left"))

            countryDao.insertCountries(country)

            val result = countryDao.getAll()

            Assert.assertEquals("India", result[0].name)
            Assert.assertEquals(1, result.size)


        }
    }
}