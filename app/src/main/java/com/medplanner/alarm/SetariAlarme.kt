package com.medplanner.alarm

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SetariAlarme @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("setari_alarme", Context.MODE_PRIVATE)

    /**
     * Cat suna alarma inainte sa taca si sa lase o notificare persistenta.
     * Fara aceasta limita, o alarma la 3 noaptea suna pana se descarca telefonul.
     */
    var durataSunareMinute: Int
        get() = prefs.getInt(CHEIE_DURATA, 5)
        set(valoare) = prefs.edit().putInt(CHEIE_DURATA, valoare).apply()

    /** Amanarile nu sunt limitate ca numar — decizie de produs, vezi spec sectiunea 7. */
    val amanariDisponibile: List<Int> = listOf(15, 30)

    private companion object {
        const val CHEIE_DURATA = "durata_sunare_minute"
    }
}
