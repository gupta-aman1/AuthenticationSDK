package com.example.jmd.utils

import com.google.gson.Gson
import jakarta.inject.Inject

class JsonParser @Inject constructor() {

     val gson = Gson()

    fun toJson(data: Any): String = gson.toJson(data)

    inline fun <reified T> fromJson(json: String): T {
        return gson.fromJson(json, T::class.java)
    }
}