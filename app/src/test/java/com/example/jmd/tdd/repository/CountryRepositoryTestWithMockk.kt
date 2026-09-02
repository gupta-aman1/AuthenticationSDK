package com.example.jmd.tdd.repository

import com.example.jmd.tdd.CountryDao
import com.example.jmd.tdd.CountryService
import com.example.jmd.tdd.model.Country
import io.ktor.client.plugins.api.SetupRequest
import io.mockk.MockKAnnotations
import io.mockk.Runs
import io.mockk.clearAllMocks
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.impl.annotations.MockK
import io.mockk.just
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test

class CountryRepositoryTestWithMockk {

    @MockK
    private lateinit var countryDao: CountryDao

    @MockK
    private lateinit var countryService : CountryService

    private lateinit var countryRepository: CountryRepository



    @Before
    fun setUp()
    {
        MockKAnnotations.init(this)
        countryRepository = CountryRepository(countryDao,countryService)
    }


    private val allCountries = listOf(Country("India","left"),
        Country("USA","right"),
        Country("UK","left"))


    private val remoteCountries = listOf(Country("Japan","left"),
        Country("Canada","right"))

    @After
    fun tearDown(){
        clearAllMocks()
    }


    @Test
    fun `Get All Data From DAO`()
    {
        runTest {
            //Arrange
            coEvery { countryDao.getAll() } returns allCountries

            //Act
            val result = countryRepository.getAll()

            //Assert

            Assert.assertEquals(3,result.size)


            coVerify(exactly = 1) { countryDao.getAll() }
            coVerify(exactly = 0) { countryService.fetchAll() }
            coVerify(exactly = 0) { countryDao.insertCountries(any()) }
        }

    }

    @Test
    fun `Get all data from Remote`()
    {

        runTest {
            coEvery { countryDao.getAll() } returns emptyList()
            coEvery { countryService.fetchAll() } returns remoteCountries
            coEvery { countryDao.insertCountries(any()) } just Runs

            val result = countryRepository.getAll()

            Assert.assertEquals(2,result.size)

            coVerify(exactly = 1) { countryDao.getAll() }
            coVerify(exactly = 1) {countryService.fetchAll() }
            coVerify(exactly = 1) {countryDao.insertCountries(any()) }

        }
    }



    @Test
    fun `Test Get All Left`(){
        runTest {

            //Arrange

            coEvery { countryDao.getAll() } returns allCountries

            val result = countryRepository.getListByDriveSide("left")

            Assert.assertEquals("India",result[0].name)
            Assert.assertEquals(2,result.size)
            Assert.assertEquals("UK",result[1].name)


            coVerify (exactly = 1){countryDao.getAll()  }
        }

    }
}
