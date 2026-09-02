package com.example.jmd.tdd.repository

import com.example.jmd.doubles.FakeCountryDao
import com.example.jmd.doubles.StubCountryDao
import com.example.jmd.doubles.StubCountryRemoteService
import com.example.jmd.doubles.ThrowingRemoteServiceStub
import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test


class CountryRepositoryTest{
    private lateinit var countryDao: CountryDao
    private lateinit var repository: CountryRepository

    private lateinit var countryRemoteService: CountryService



    @Before
    fun setUp(){
        //countryDao = StubCountryDao()
        /*countryDao = FakeCountryDao(
            listOf(
                Country("India","left"),
                Country("USA","right"),
                Country("UK","left")
            )
        )*/
        countryDao = FakeCountryDao()
        countryRemoteService = StubCountryRemoteService()

        repository = CountryRepository(countryDao,countryRemoteService)

    }



    @Test
    fun getAllTest()
    {

        runBlocking {
             val result = repository.getAll()

            assertEquals(2,result.size)
            assert(result.isNotEmpty())
            assert(result[0].name == "Japan")
        }
    }

    @Test
    fun `empty dao list triggers remote fetch & caches result`(){

        runBlocking {

            val result = repository.getAll()
            assertEquals(2,result.size)
            assertEquals(2,countryDao.getAll().size)

        }

    }

    @Test
    fun `non empty dao should return from local only not from service`(){
        runBlocking {
            countryDao.insertCountries(listOf(Country("India","left")))   //warm cache
            val result = repository.getAll()
            assertEquals(1,result.size)
        }
    }

    @Test
    fun `Remote service failure fallback to Dao`(){

        runBlocking {
            countryDao.insertCountries(listOf(Country("India","left")))
            repository = CountryRepository(countryDao, ThrowingRemoteServiceStub())

            val result = repository.getAll()
            assertEquals(1,result.size)
            assertEquals("India",result[0].name)

        }
    }

    @Test
    fun `Remote service failure fallback to Dao with prepopulated data`(){

        runBlocking {
            repository = CountryRepository(countryDao, ThrowingRemoteServiceStub())
            countryDao.insertCountries(listOf(Country("India","left")))


            val result = repository.getAll()
            assertEquals(1,result.size)
            assertEquals("India",result[0].name)

        }
    }


}