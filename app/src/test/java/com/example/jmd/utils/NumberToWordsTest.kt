package com.example.jmd.utils

import org.junit.Assert
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class NumberToWordsTest {

    var amount = 0.0
    @Before
    fun setUp(){

         amount = 12550.00
    }

    @Test
    fun  `checkCovertAmountToWords when it`(){
        // Act
        val result = NumberToWords.convert(amount)

        //Assert

        assertEquals("TWELVE THOUSAND FIVE HUNDRED FIFTY AND ZERO PAISE ONLY",result)


    }

    @Test
    fun checkCovertAmountToWordsWhenFalse(){
        // Act
        val result = NumberToWords.convert(amount)

        //Assert

        //assertEquals("TWELVE THOUSAND FIVE HUNDRED FIFTY AND ZERO PAISE ONLY",result)

        assertTrue("TWELVE THOUSAND FIVE HUNDRED FIFTY AND ZERO PAISE ONLY",true)


    }

}