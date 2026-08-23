package com.medplanner

import android.app.Application
import com.medplanner.alarm.creeazaCanale
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedPlannerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        creeazaCanale(this)
    }
}
