package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import com.medplanner.ui.ActivitatePrincipala
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Programeaza alarma reala prin `setAlarmClock`, cand are permisiunea de alarme
 * exacte (altfel coboara, vezi [armeazaCatDeBine]).
 *
 * `setAlarmClock` si nu `setExactAndAllowWhileIdle`: a doua e gatuita la
 * aproximativ o declansare la 9 minute in Doze adanc, ceea ce transforma o
 * alarma de 08:00 intr-una de 08:07. `setAlarmClock` iese complet din Doze si
 * afiseaza pictograma de ceas in bara de stare — o confirmare vizuala permanenta
 * ca sistemul cunoaste urmatoarea doza.
 */
@Singleton
class ProgramatorAlarmManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val stare: StareAlarmaStocata,
) : ProgramatorAlarme {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    override fun armeaza(alarma: AlarmaProgramata) {
        val operatie = pendingIntent(alarma, PendingIntent.FLAG_UPDATE_CURRENT)!!

        // Apasarea pictogramei de ceas din bara de stare deschide aplicatia.
        val afisare = PendingIntent.getActivity(
            context,
            COD_AFISARE,
            Intent(context, ActivitatePrincipala::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Fara permisiunea de alarme exacte coboara la o armare mai slaba, in loc
        // sa arunce. Ecranul de configurare il duce pe utilizator sa o acorde, iar
        // la acordare ReceptorSistem re-armeaza ca alarma de ceas.
        val fel = alarmManager.armeazaCatDeBine(alarma.laMomentul.toEpochMilli(), operatie, afisare)

        stare.salveaza(alarma, cuPermisiune = fel == FelArmare.CEAS)
    }

    override fun dezarmeaza() {
        pendingIntent(null, PendingIntent.FLAG_NO_CREATE)?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
        stare.sterge()
    }

    /**
     * Starea persistata, dar numai daca PendingIntent-ul mai exista.
     *
     * Daca sistemul a curatat alarmele — repornire, sau producatorul telefonului
     * a oprit procesul — PendingIntent-ul dispare, iar starea salvata singura ar
     * minti. Cainele de paza se bazeaza pe aceasta distinctie.
     */
    override fun armata(): AlarmaProgramata? {
        val salvata = stare.citeste() ?: return null
        val exista = pendingIntent(null, PendingIntent.FLAG_NO_CREATE) != null
        // Revocarea permisiunii de alarme exacte anuleaza alarma de ceas si opreste
        // procesul, dar intentul ramane (verificat pe emulator, API 34). Fara
        // aceasta verificare, alarma pierduta ar parea armata si n-ar mai repune-o
        // nimeni.
        val anulataLaRevocare = stare.armataCuPermisiune() && !poateProgramaExact()
        return if (exista && !anulataLaRevocare) salvata else null
    }

    fun poateProgramaExact(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) alarmManager.canScheduleExactAlarms() else true

    /**
     * Egalitatea PendingIntent-urilor ignora extras, deci o cautare cu
     * FLAG_NO_CREATE si un intent fara extras gaseste intentul armat anterior.
     */
    private fun pendingIntent(alarma: AlarmaProgramata?, flag: Int): PendingIntent? {
        val intent = Intent(context, ReceptorAlarma::class.java).apply {
            action = ReceptorAlarma.ACTIUNE_DECLANSARE
            alarma?.let {
                putExtra(ReceptorAlarma.EXTRA_DOZA_ID, it.dozaId)
                putExtra(ReceptorAlarma.EXTRA_MOMENT, it.laMomentul.toEpochMilli())
            }
        }
        return PendingIntent.getBroadcast(
            context,
            COD_CERERE,
            intent,
            flag or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private companion object {
        /** O singura alarma armata la un moment dat, deci un singur cod de cerere. */
        const val COD_CERERE = 1

        /** Cod distinct: altfel FLAG_UPDATE_CURRENT ar suprascrie intentul de declansare. */
        const val COD_AFISARE = 2
    }
}
