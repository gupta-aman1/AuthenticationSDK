package com.example.jmd.database

import com.example.jmd.doubles.FakeCountryDao
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.model.Country
import kotlinx.coroutines.test.runTest
import org.junit.Assert
import org.junit.Before
import org.junit.Test

class InMemoryCountryDaoTest  {


    private lateinit var fakeCountryDao: InMemoryCountryDao


    @Before
    fun setUp(){

        fakeCountryDao = InMemoryCountryDao()
    }



    @Test
    fun inserAndReadTest(){
        runTest {
            //Arrange
            val testCountry = Country("Brazil", "right")

            //Act

            fakeCountryDao.insertCountries(listOf(testCountry))

            val result = fakeCountryDao.getAll()

            //Assert

            Assert.assertEquals(1,result.size)
            Assert.assertEquals("Brazil",result[0].name)

        }
    }
}