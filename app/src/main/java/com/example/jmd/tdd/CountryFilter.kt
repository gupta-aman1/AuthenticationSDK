package com.example.jmd.tdd

import com.example.jmd.tdd.model.Country

object CountryFilter{

    fun filterByDriveSide(countries: List<Country>, side: String):List<Country>{
        require(side == "left" || side == "right") {"Invalid drive side: $side"}
        return countries.filter { it.driveSide == side }
    }
}