package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class ReceptorAlarma : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaDeclansare

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTIUNE_DECLANSARE) return
        val dozaId = intent.getStringExtra(EXTRA_DOZA_ID) ?: return
        val moment = intent.getLongExtra(EXTRA_MOMENT, -1L)

        // Sunarea porneste PRIMA. Declansarea unei alarme exacte acorda o
        // fereastra scurta de pornire din fundal; orice lucru cu baza de date
        // facut inainte risca sa o consume.
        ContextCompat.startForegroundService(context, ServiciuAlarma.intentPornire(context, dozaId))

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.declansat(dozaId, if (moment >= 0) Instant.ofEpochMilli(moment) else null)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTIUNE_DECLANSARE = "com.medplanner.DECLANSARE_ALARMA"
        const val EXTRA_DOZA_ID = "doza_id"
        const val EXTRA_MOMENT = "moment"
    }
}
