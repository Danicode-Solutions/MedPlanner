package com.medplanner.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.medplanner.aplicatie.ServiciiDoze
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

class LogicaActiuni @Inject constructor(
    private val servicii: ServiciiDoze,
) {

    suspend fun executa(actiune: String, dozaIds: List<String>) {
        when {
            actiune == AM_LUAT -> dozaIds.forEach { servicii.confirma(it) }
            actiune == SAR -> dozaIds.forEach { servicii.sari(it) }
            actiune.startsWith("$AMANA:") -> {
                val minute = actiune.substringAfter(':').toLongOrNull() ?: return
                dozaIds.forEach { servicii.amana(it, minute) }
            }
        }
    }

    companion object {
        const val AM_LUAT = "com.medplanner.AM_LUAT"
        const val AMANA = "com.medplanner.AMANA"
        const val SAR = "com.medplanner.SAR"
        const val EXTRA_DOZA_IDS = "doza_ids"
    }
}

@AndroidEntryPoint
class ReceptorActiuniAlarma : BroadcastReceiver() {

    @Inject lateinit var logica: LogicaActiuni

    override fun onReceive(context: Context, intent: Intent) {
        val actiune = intent.action ?: return
        val dozaIds = intent.getStringArrayListExtra(LogicaActiuni.EXTRA_DOZA_IDS)?.toList().orEmpty()
        if (dozaIds.isEmpty()) return

        // Sunetul se opreste imediat, fara sa astepte baza de date.
        runCatching { context.startService(ServiciuAlarma.intentOprire(context)) }

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                logica.executa(actiune, dozaIds)
            } finally {
                pending.finish()
            }
        }
    }
}
