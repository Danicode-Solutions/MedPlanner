package com.medplanner.data.sincronizare

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface PunctDeIntrareSincronizare {
    fun sincronizator(): Sincronizator
}

/**
 * Acelasi tipar ca LucratorPaza: EntryPoint in loc de @HiltWorker, ca sa nu fie
 * nevoie de androidx.hilt:hilt-work si de o Configuration.Provider proprie.
 */
class LucratorSincronizare(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sincronizator = EntryPointAccessors
            .fromApplication(applicationContext, PunctDeIntrareSincronizare::class.java)
            .sincronizator()

        val raport = sincronizator.ruleaza(inputData.getString(CHEIE_MOTIV) ?: "necunoscut")

        // `retry` si nu `failure`: WorkManager reia cu backoff, ceea ce e exact
        // ce trebuie facut cand reteaua a cazut la mijloc. Dar nu si cand
        // sincronizarea nu e configurata — acolo reincercarea n-are ce sa
        // schimbe pana nu intervine utilizatorul.
        return when {
            raport.esec == null -> Result.success()
            raport.meritaReincercat -> Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        const val CHEIE_MOTIV = "motiv"
    }
}

object Sincronizare {
    private const val PERIODIC = "sincronizare_periodica"
    private const val ACUM = "sincronizare_acum"

    private val doarCuRetea = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Plasa de siguranta: la 15 minute, cand exista retea. */
    fun programeaza(context: Context) {
        val cerere = PeriodicWorkRequestBuilder<LucratorSincronizare>(15, TimeUnit.MINUTES)
            .setConstraints(doarCuRetea)
            .setInputData(workDataOf(LucratorSincronizare.CHEIE_MOTIV to "periodic"))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, cerere)
    }

    /**
     * Runda imediata, cu doua secunde de asteptare.
     *
     * Temporizarea nu se scrie de mana: REPLACE pe un nume unic o da gratis —
     * fiecare cerere noua o inlocuieste pe cea care astepta, deci o editare in
     * rafala produce o singura runda, nu zece.
     */
    fun acum(context: Context, motiv: String) {
        val cerere = OneTimeWorkRequestBuilder<LucratorSincronizare>()
            .setConstraints(doarCuRetea)
            .setInitialDelay(2, TimeUnit.SECONDS)
            .setInputData(workDataOf(LucratorSincronizare.CHEIE_MOTIV to motiv))
            .build()

        WorkManager.getInstance(context)
            .enqueueUniqueWork(ACUM, ExistingWorkPolicy.REPLACE, cerere)
    }
}

@Singleton
class CerereSincronizareWorkManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : CerereSincronizare {

    // runCatching: WorkManager se initializeaza printr-un ContentProvider si nu
    // e garantat gata pe orice cale de apel. O sincronizare amanata nu are voie
    // sa opreasca o confirmare de doza.
    override fun cere(motiv: String) {
        runCatching { Sincronizare.acum(context, motiv) }
    }
}
