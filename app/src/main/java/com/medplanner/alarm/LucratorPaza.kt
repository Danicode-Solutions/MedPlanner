package com.medplanner.alarm

import android.content.Context
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PunctDeIntrarePaza {
    fun logicaPaza(): LogicaPaza
}

/**
 * Plasa de siguranta pentru cazul in care producatorul telefonului a oprit
 * procesul si a curatat alarmele.
 *
 * Foloseste un EntryPoint in loc de @HiltWorker ca sa nu fie nevoie de
 * androidx.hilt:hilt-work si de o Configuration.Provider proprie — mai putine
 * piese pentru acelasi rezultat.
 */
class LucratorPaza(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val logica = EntryPointAccessors
            .fromApplication(applicationContext, PunctDeIntrarePaza::class.java)
            .logicaPaza()

        val raport = logica.verificaSiRepara()

        // Se suna doar prima doza din lista: ecranul de alarma le afiseaza oricum
        // pe toate cele simultane, iar trei servicii pornite deodata s-ar calca
        // in sunet.
        raport.deSunatAcum.firstOrNull()?.let { dozaId ->
            runCatching {
                ContextCompat.startForegroundService(
                    applicationContext,
                    ServiciuAlarma.intentPornire(applicationContext, dozaId),
                )
            }
        }

        return Result.success()
    }
}

object Paza {
    private const val NUME = "caine_de_paza_alarme"

    fun programeaza(context: Context) {
        val cerere = PeriodicWorkRequestBuilder<LucratorPaza>(30, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            NUME,
            ExistingPeriodicWorkPolicy.KEEP,
            cerere,
        )
    }
}
