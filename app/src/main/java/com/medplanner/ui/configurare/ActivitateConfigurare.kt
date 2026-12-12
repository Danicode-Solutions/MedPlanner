package com.medplanner.ui.configurare

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import com.medplanner.R
import com.medplanner.alarm.AutoTestAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.Paza
import com.medplanner.ui.TemaMedPlanner
import com.medplanner.ui.comun.FundalEcran
import com.medplanner.ui.sanatate.ActivitateSanatate
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ActivitateConfigurare : ComponentActivity() {

    @Inject lateinit var autoTest: AutoTestAlarme
    @Inject lateinit var motor: MotorAlarme

    /** Starea se reciteste in onResume, ca revenirea din setari sa o actualizeze. */
    private var stare by mutableStateOf<StarePermisiuni?>(null)
    private var testPornit by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Aici, nu in Application.onCreate: WorkManager se initializeaza printr-un
        // ContentProvider si nu e garantat gata acolo.
        runCatching { Paza.programeaza(this) }

        stare = citestePermisiuni(this)

        // Antetul teal se intinde pana sus, ca pe restul ecranelor.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            TemaMedPlanner {
                val cerereNotificari = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { stare = citestePermisiuni(this) }

                val curenta = stare ?: return@TemaMedPlanner
                val producator = GhidAutostart.producatorCurent()

                FundalEcran {
                EcranConfigurare(
                    pasi = listOf(
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_alarme_exacte),
                            explicatie = stringResource(R.string.pas_alarme_exacte_explicatie),
                            gata = curenta.alarmeExacte,
                            actiune = { deschide(intentAlarmeExacte()) },
                        ),
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_notificari),
                            explicatie = stringResource(R.string.pas_notificari_explicatie),
                            gata = curenta.notificari,
                            actiune = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    cerereNotificari.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                        ),
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_ecran_plin),
                            explicatie = stringResource(R.string.pas_ecran_plin_explicatie),
                            gata = curenta.ecranPlin,
                            actiune = { deschide(intentEcranPlin()) },
                            // Butonul ramane la vedere chiar cand pasul pare
                            // gata: pe Android 16, `canUseFullScreenIntent()` a
                            // raportat adevarat pentru o permisiune pe care
                            // sistemul o respingea la fiecare declansare
                            // (appop USE_FULL_SCREEN_INTENT in modul „default").
                            // Alarma se degrada tacut la o notificare obisnuita,
                            // iar butonul care ar fi reparat-o statea ascuns
                            // tocmai fiindca starea parea buna.
                            butonMereu = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
                        ),
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_nu_deranja),
                            explicatie = stringResource(R.string.pas_nu_deranja_explicatie),
                            gata = curenta.nuDeranja,
                            actiune = {
                                deschide(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                            },
                        ),
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_baterie),
                            explicatie = stringResource(R.string.pas_baterie_explicatie),
                            gata = curenta.scutitDeOptimizare,
                            actiune = { deschide(intentBaterie()) },
                        ),
                        PasConfigurare(
                            titlu = stringResource(R.string.pas_autostart),
                            explicatie = stringResource(R.string.pas_autostart_explicatie),
                            gata = null, // nu se poate citi din cod
                            actiune = { deschide(GhidAutostart.intentPentru(producator)) },
                        ),
                    ),
                    instructiuniAutostart = stringResource(GhidAutostart.instructiuni(producator)),
                    autoTestPornit = testPornit,
                    laAutoTest = {
                        autoTest.porneste()
                        testPornit = true
                        Toast.makeText(this, R.string.autotest_pornit, Toast.LENGTH_LONG).show()
                    },
                    laSanatate = { startActivity(ActivitateSanatate.intent(this)) },
                    laInapoi = ::finish,
                )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        stare = citestePermisiuni(this)
        // De aici pleaca omul in setari. Daca a retras permisiunea de alarme
        // exacte, Android a anulat alarma fara niciun anunt; o repunem la
        // intoarcere, nu abia la urmatoarea rulare a cainelui de paza.
        lifecycleScope.launch { runCatching { motor.rearmeaza("revenire in aplicatie") } }
    }

    /**
     * Ecranele proprietare dispar si se redenumesc intre versiuni. La esec se
     * deschide ecranul de detalii al aplicatiei, iar instructiunile scrise raman
     * afisate oricum.
     */
    private fun deschide(intent: Intent?) {
        val tinta = intent ?: GhidAutostart.intentSetariAplicatie(this)
        runCatching { startActivity(tinta) }
            .onFailure {
                runCatching { startActivity(GhidAutostart.intentSetariAplicatie(this)) }
            }
    }

    private fun intentAlarmeExacte(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
        } else null

    private fun intentEcranPlin(): Intent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Intent(
                Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                Uri.parse("package:$packageName"),
            )
        } else null

    @Suppress("BatteryLife")
    private fun intentBaterie(): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName"),
        )
}
