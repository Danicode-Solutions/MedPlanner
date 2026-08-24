package com.medplanner.alarm

import android.content.Context
import com.medplanner.domain.alarma.VegheProgramata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ce veghe am armat, persistat. Acelasi rol ca StareAlarmaStocata, in fisier de
 * preferinte separat — ca sa nu existe nicio cale prin care una s-o stearga pe
 * cealalta.
 */
@Singleton
class StareVegheStocata @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("veghe", Context.MODE_PRIVATE)

    fun salveaza(veghe: VegheProgramata) {
        prefs.edit()
            .putString(CHEIE_DOZA, veghe.dozaId)
            .putLong(CHEIE_MOMENT, veghe.laMomentul.toEpochMilli())
            .apply()
    }

    fun citeste(): VegheProgramata? {
        val dozaId = prefs.getString(CHEIE_DOZA, null) ?: return null
        val moment = prefs.getLong(CHEIE_MOMENT, -1L)
        if (moment < 0) return null
        return VegheProgramata(dozaId, Instant.ofEpochMilli(moment))
    }

    fun sterge() {
        prefs.edit().remove(CHEIE_DOZA).remove(CHEIE_MOMENT).apply()
    }

    private companion object {
        const val CHEIE_DOZA = "doza_id"
        const val CHEIE_MOMENT = "moment"
    }
}
