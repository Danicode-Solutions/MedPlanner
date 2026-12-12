package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.sincronizare.Sincronizare
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

class LogicaSistem @Inject constructor(
    private val servicii: ServiciiDoze,
    private val jurnal: JurnalAlarme,
) {

    suspend fun laEveniment(actiune: String) {
        if (actiune == ACTIUNE_PERMISIUNE_ALARME_EXACTE) {
            // Android il trimite doar la acordare (revocarea opreste procesul).
            // Armarea care urmeaza ajunge in jurnal ca ARMATA, cu actiunea ca sursa.
            servicii.laPermisiuneAlarmeExacte(actiune)
            return
        }

        val tip = when (actiune) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> TipEvenimentAlarma.PORNIRE_SISTEM

            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_DATE_CHANGED -> TipEvenimentAlarma.SCHIMBARE_FUS

            else -> return
        }

        jurnal.inregistreaza(tip = tip, sursa = actiune)

        // Ambele cazuri cer acelasi lucru: dozele viitoare se recalculeaza pe
        // ofsetul curent, apoi se re-armeaza. Alarmele AlarmManager se pierd la
        // repornire, iar momentele absolute devin gresite la schimbarea orei.
        servicii.laSchimbareDeTimp(actiune)
    }

    companion object {
        /**
         * `AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` (API 31),
         * scris ca text ca sa se compare si pe minSdk 26.
         */
        const val ACTIUNE_PERMISIUNE_ALARME_EXACTE =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }
}

@AndroidEntryPoint
class ReceptorSistem : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaSistem

    override fun onReceive(context: Context, intent: Intent) {
        val actiune = intent.action ?: return

        // Repornirea curata si lucrarile periodice de pe unele telefoane.
        // KEEP face apelul idempotent.
        runCatching { Paza.programeaza(context) }
        runCatching { Sincronizare.programeaza(context) }

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.laEveniment(actiune)
            } finally {
                pending.finish()
            }
        }
    }
}
