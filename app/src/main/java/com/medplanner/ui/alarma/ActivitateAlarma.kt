package com.medplanner.ui.alarma

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.medplanner.alarm.ServiciuAlarma
import com.medplanner.ui.TemaMedPlanner
import com.medplanner.ui.comun.FundalEcran
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ActivitateAlarma : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ecranul se aprinde peste ecranul blocat. Fara aceste trei apeluri,
        // fullScreenIntent afiseaza doar o notificare extinsa.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        getSystemService(KeyguardManager::class.java)?.requestDismissKeyguard(this, null)

        val dozaIds = intent.getStringArrayListExtra(EXTRA_DOZA_IDS)?.toList().orEmpty()

        // Antetul teal se intinde pana sus, ca pe restul ecranelor.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            TemaMedPlanner {
                FundalEcran {
                    val model: ModelAlarma = viewModel()
                    val continut by model.continut.collectAsState()

                    LaunchedEffect(dozaIds) { model.incarca(dozaIds) }

                    continut?.let { c ->
                        EcranAlarma(
                            continut = c,
                            amanari = model.setari.amanariDisponibile,
                            laAmLuatTot = { model.amLuatTot(c.dozaIds, ::inchide) },
                            laAmanare = { minute -> model.amana(c.dozaIds, minute.toLong(), ::inchide) },
                            laSarPeste = { model.sar(c.dozaIds, ::inchide) },
                            laConfirmareIndividuala = model::amLuat,
                        )
                    }
                }
            }
        }
    }

    private fun inchide() {
        runCatching { startService(ServiciuAlarma.intentOprire(this)) }
        finish()
    }

    companion object {
        private const val EXTRA_DOZA_IDS = "doza_ids"

        fun intent(context: Context, dozaIds: List<String>): Intent =
            Intent(context, ActivitateAlarma::class.java)
                .putStringArrayListExtra(EXTRA_DOZA_IDS, ArrayList(dozaIds))
    }
}
