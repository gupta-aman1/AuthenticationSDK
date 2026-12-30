package com.example.jmd.features.poscan.di

import com.example.jmd.features.poscan.ocr.MlKitOcrEngine
import com.example.jmd.features.poscan.ocr.OcrEngine
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class PoScanModule {

    @Binds
    abstract fun bindOcrEngine(impl: MlKitOcrEngine): OcrEngine
}
