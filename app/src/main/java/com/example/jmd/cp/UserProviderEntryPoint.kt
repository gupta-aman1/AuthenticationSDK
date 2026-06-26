package com.example.jmd.cp


import com.example.jmd.database.entity.AppDatabase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface UserProviderEntryPoint {

    fun appDatabase(): AppDatabase
}