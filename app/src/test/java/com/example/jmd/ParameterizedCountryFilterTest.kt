package com.example.jmd

import com.example.jmd.tdd.CountryFilter
import com.example.jmd.tdd.model.Country
import org.junit.After
import org.junit.Assert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class ParameterizedCountryFilterTest(private val inputDatadriveSide: String,
    private val expectedCount:Int) {


    companion object{
        @JvmStatic
        @Parameterized.Parameters(name = "Drive Side : {0}, expectedCount : {1}")
        fun data(): Collection<Array<Any>>
        {
            return listOf(
                arrayOf("left",2),
                arrayOf("right",1),
                arrayOf("middle",0)
            )
        }
    }

    private var countries = listOf<Country>()

    @Before
    fun setup(){
        countries = listOf(
            Country("India", "left"),
            Country("USA", "right"),
            Country("UK", "left")
        )
    }

    @After
    fun tearDown(){
        countries = listOf<Country>()
    }

    @Test
    fun test_filterByDriveSide_parameterized()
    {
        if(inputDatadriveSide == "middle"){
            val exception = assertThrows(IllegalArgumentException::class.java){
                CountryFilter.filterByDriveSide(countries, "middle")
            }

            assertEquals("Invalid drive side: middle", exception.message)
        }
        else {
            val result = CountryFilter.filterByDriveSide(countries, inputDatadriveSide)
            Assert.assertEquals(expectedCount, result.size)
        }
    }
}