package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.medplanner.R
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.domain.Ceas
import com.medplanner.domain.prezentare.cuNumar
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

const val SURSA_AUTOTEST = "autotest"

data class RezultatProba(
    val planificatLa: Instant,
    val declansatLa: Instant?,
    val intarziereMs: Long?,
)

/**
 * Doua alarme de proba, la 60 de secunde si la 15 minute.
 *
 * Cea de 60 de secunde verifica traseul de baza. Cea de 15 minute e cea care
 * conteaza: se declanseaza dupa ce telefonul a apucat sa intre in Doze, deci
 * masoara exact ce se intampla noaptea.
 */
class AutoTestAlarme @Inject constructor(
    @ApplicationContext private val context: Context,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    private val alarmManager: AlarmManager = context.getSystemService(AlarmManager::class.java)

    fun porneste() {
        listOf(60L to COD_PROBA_SCURTA, 900L to COD_PROBA_LUNGA).forEach { (secunde, cod) ->
            val moment = ceas.acum().plusSeconds(secunde)
            // Aceeasi armare ca alarma reala: butonul e pe ecranul de configurare,
            // deci poate fi apasat inainte de permisiunea de alarme exacte, iar
            // proba trebuie sa masoare exact ce ar face si alarma dozei.
            alarmManager.armeazaCatDeBine(moment.toEpochMilli(), pendingIntent(moment, cod), afisare = null)
        }
    }

    suspend fun rezultate(): List<RezultatProba> =
        jurnal.evenimenteBrute(Duration.ofDays(1))
            .filter { it.sursa == SURSA_AUTOTEST && it.tip == TipEvenimentAlarma.DECLANSATA }
            .map {
                RezultatProba(
                    planificatLa = Instant.ofEpochMilli(it.plannedAt ?: it.actualAt),
                    declansatLa = Instant.ofEpochMilli(it.actualAt),
                    intarziereMs = it.deltaMs,
                )
            }

    private fun pendingIntent(moment: Instant, cod: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            cod,
            Intent(context, ReceptorAutoTest::class.java)
                .setAction(ACTIUNE_PROBA)
                .putExtra(EXTRA_PLANIFICAT, moment.toEpochMilli()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    companion object {
        const val ACTIUNE_PROBA = "com.medplanner.PROBA_ALARMA"
        const val EXTRA_PLANIFICAT = "planificat_la"
        private const val COD_PROBA_SCURTA = 90
        private const val COD_PROBA_LUNGA = 91
    }
}

@AndroidEntryPoint
class ReceptorAutoTest : BroadcastReceiver() {

    @Inject lateinit var jurnal: JurnalAlarme
    @Inject lateinit var ceas: Ceas

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != AutoTestAlarme.ACTIUNE_PROBA) return
        val planificat = intent.getLongExtra(AutoTestAlarme.EXTRA_PLANIFICAT, -1L)
        val intarziereMs = if (planificat >= 0) ceas.acum().toEpochMilli() - planificat else 0L

        notifica(context, intarziereMs)

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                jurnal.inregistreaza(
                    tip = TipEvenimentAlarma.DECLANSATA,
                    plannedAt = if (planificat >= 0) Instant.ofEpochMilli(planificat) else null,
                    sursa = SURSA_AUTOTEST,
                )
            } finally {
                pending.finish()
            }
        }
    }

    /**
     * Daca utilizatorul a lasat telefonul cu ecranul stins, textul notificarii
     * e singurul mod in care afla rezultatul fara sa deschida aplicatia.
     */
    private fun notifica(context: Context, intarziereMs: Long) {
        val minute = (intarziereMs / 60_000L).toInt()
        val text = if (intarziereMs <= TOLERANTA_LA_TIMP_MS) {
            context.getString(R.string.autotest_rezultat_la_timp)
        } else {
            context.getString(
                R.string.autotest_rezultat_intarziat,
                cuNumar(minute, "minut", "minute"),
            )
        }

        val notificare = NotificationCompat.Builder(context, Canale.RESTANTE)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(context.getString(R.string.autotest_titlu))
            .setContentText(text)
            .setAutoCancel(true)
            .build()

        runCatching {
            context.getSystemService(android.app.NotificationManager::class.java)
                .notify(intarziereMs.hashCode(), notificare)
        }
    }
}
