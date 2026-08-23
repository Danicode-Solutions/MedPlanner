package com.medplanner.alarm

import android.content.Context
import com.medplanner.domain.alarma.AlarmaProgramata
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ce alarma am armat, persistat.
 *
 * AlarmManager nu ofera nicio interogare de tipul „ce am eu programat", iar
 * procesul aplicatiei moare des. Fara aceasta stare, dupa fiecare repornire de
 * proces am considera ca nu e nimic armat si am re-arma inutil.
 */
@Singleton
class StareAlarmaStocata @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("alarma", Context.MODE_PRIVATE)

    fun salveaza(alarma: AlarmaProgramata) {
        prefs.edit()
            .putString(CHEIE_DOZA, alarma.dozaId)
            .putLong(CHEIE_MOMENT, alarma.laMomentul.toEpochMilli())
            .apply()
    }

    fun citeste(): AlarmaProgramata? {
        val dozaId = prefs.getString(CHEIE_DOZA, null) ?: return null
        val moment = prefs.getLong(CHEIE_MOMENT, -1L)
        if (moment < 0) return null
        return AlarmaProgramata(dozaId, Instant.ofEpochMilli(moment))
    }

    fun sterge() {
        prefs.edit().remove(CHEIE_DOZA).remove(CHEIE_MOMENT).apply()
    }

    private companion object {
        const val CHEIE_DOZA = "doza_id"
        const val CHEIE_MOMENT = "moment"
    }
}
