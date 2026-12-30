package com.example.jmd

import android.app.Application
import com.example.jmd.features.poscan.imaging.ScanFileStore
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class EnterpriseApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ScanFileStore.clearLeftovers(this)
    }
}
