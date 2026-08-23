package com.medplanner

import android.app.Application
import android.app.LocaleManager
import android.os.Build
import android.os.LocaleList
import com.medplanner.alarm.creeazaCanale
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedPlannerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        fixeazaLimbaRomana()
        creeazaCanale(this)

        // Cainele de paza NU se programeaza aici. WorkManager se initializeaza
        // printr-un ContentProvider, iar in acest punct nu e garantat gata —
        // sub Robolectric arunca IllegalStateException si pica orice test care
        // porneste aplicatia. Programarea se face din carcasele care au deja un
        // context viu: ReceptorSistem si ActivitatePrincipala.
    }

    /**
     * Aplicatia exista doar in romana. Fara aceasta fixare, pe un telefon setat
     * pe alta limba selectoarele de data si ora din Material3 apar in engleza,
     * intr-o interfata altfel romaneasca.
     *
     * Se seteaza o singura data: daca utilizatorul alege explicit alta limba din
     * setarile de sistem, alegerea lui ramane.
     */
    private fun fixeazaLimbaRomana() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        runCatching {
            val manager = getSystemService(LocaleManager::class.java) ?: return
            if (manager.applicationLocales.isEmpty) {
                manager.applicationLocales = LocaleList.forLanguageTags("ro")
            }
        }
    }
}
