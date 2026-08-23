package com.medplanner

import android.app.Application
import com.medplanner.alarm.creeazaCanale
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedPlannerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        creeazaCanale(this)

        // Cainele de paza NU se programeaza aici. WorkManager se initializeaza
        // printr-un ContentProvider, iar in acest punct nu e garantat gata —
        // sub Robolectric arunca IllegalStateException si pica orice test care
        // porneste aplicatia. Programarea se face din carcasele care au deja un
        // context viu: ReceptorSistem si ActivitateConfigurare.
    }
}
