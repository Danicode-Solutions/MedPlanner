package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.medplanner.domain.alarma.ProgramatorVeghe
import com.medplanner.domain.alarma.VegheProgramata
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programeaza veghea de escaladare.
 *
 * `setAndAllowWhileIdle`, nu `setAlarmClock`. O alerta de escaladare n-are
 * nevoie de precizie la secunda: intarzierea de pana la cateva minute pe care o
 * accepta Doze e nesemnificativa fata de cele 30 sau 60 de minute de escaladare.
 * In schimb, `setAlarmClock` ar pune o a doua pictograma de ceas in bara de
 * stare — confuz, fiindca nu e o alarma pentru utilizator — si ar consuma din
 * bugetul de alarme exacte de care are nevoie doza, care chiar are nevoie.
 */
@Singleton
class ProgramatorVegheAlarmManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stare: StareVegheStocata,
) : ProgramatorVeghe {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun armeaza(veghe: VegheProgramata) {
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            veghe.laMomentul.toEpochMilli(),
            pendingIntent(veghe, PendingIntent.FLAG_UPDATE_CURRENT)!!,
        )
        stare.salveaza(veghe)
    }

    override fun dezarmeaza() {
        pendingIntent(null, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
        stare.sterge()
    }

    /** Aceeasi logica de adevar ca la alarma de doza: starea plus existenta intentului. */
    override fun armata(): VegheProgramata? {
        val salvata = stare.citeste() ?: return null
        val exista = pendingIntent(null, PendingIntent.FLAG_NO_CREATE) != null
        return if (exista) salvata else null
    }

    private fun pendingIntent(veghe: VegheProgramata?, flag: Int): PendingIntent? {
        val intent = Intent(context, ReceptorVeghe::class.java).apply {
            action = ReceptorVeghe.ACTIUNE_VEGHE
            veghe?.let { putExtra(ReceptorVeghe.EXTRA_DOZA_ID, it.dozaId) }
        }
        return PendingIntent.getBroadcast(
            context,
            COD_CERERE,
            intent,
            flag or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        /**
         * Cod distinct de cel al alarmei de doza (1) si de cel de afisare (2).
         *
         * Fara el, FLAG_UPDATE_CURRENT ar suprascrie intentul de doza, iar
         * alarma de dimineata ar dispărea in ziua in care cineva bifeaza
         * „sunt ingrijitor".
         */
        const val COD_CERERE = 10
    }
}
