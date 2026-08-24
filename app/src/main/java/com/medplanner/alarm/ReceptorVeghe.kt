package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Veghea de escaladare a sunat.
 *
 * Spre deosebire de ReceptorAlarma, nu porneste niciun serviciu in prim-plan si
 * nu deschide niciun ecran: escaladarea e o notificare, nu o alarma. Regula din
 * spec, sectiunea 15.8 — ecranul plin e rezervat dozelor proprii.
 */
@AndroidEntryPoint
class ReceptorVeghe : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaVeghe

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTIUNE_VEGHE) return

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.declansat().forEach { afiseazaEscaladare(context, it) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTIUNE_VEGHE = "com.medplanner.VEGHE_ESCALADARE"
        const val EXTRA_DOZA_ID = "doza_id"
    }
}
