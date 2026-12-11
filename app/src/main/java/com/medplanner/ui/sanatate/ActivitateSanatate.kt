package com.medplanner.ui.sanatate

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.medplanner.ui.TemaMedPlanner
import com.medplanner.ui.comun.FundalEcran
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ActivitateSanatate : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Antetul teal se intinde pana sus, ca pe restul ecranelor.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        setContent {
            TemaMedPlanner {
                FundalEcran {
                    val model: ModelSanatate = viewModel()
                    val stare by model.stare.collectAsState()

                    LaunchedEffect(Unit) { model.reincarca() }

                    EcranSanatateAlarme(
                        stare = stare,
                        laConfigurare = {
                            startActivity(
                                Intent(
                                    this@ActivitateSanatate,
                                    com.medplanner.ui.configurare.ActivitateConfigurare::class.java,
                                )
                            )
                        },
                        laInapoi = ::finish,
                    )
                }
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, ActivitateSanatate::class.java)
    }
}
