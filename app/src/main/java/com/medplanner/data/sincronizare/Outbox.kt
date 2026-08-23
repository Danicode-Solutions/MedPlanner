package com.medplanner.data.sincronizare

import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.domain.Ceas
import java.time.Duration
import javax.inject.Inject
import javax.inject.Singleton

/** Ce e de trimis, si marcarea a ce a plecat. */
@Singleton
class Outbox @Inject constructor(
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val ceas: Ceas,
) {

    suspend fun aduna(): LotSincronizare {
        val acum = ceas.acum()
        return LotSincronizare(
            persoane = persoane.deTrimis(),
            tratamente = tratamente.deTrimis(),
            doze = doze.deTrimisInFereastra(
                acum.minus(Duration.ofDays(ZILE_FEREASTRA_SINCRONIZARE)).toEpochMilli()
            ),
            miscariStoc = miscari.deTrimis(),
            pana = acum.toEpochMilli(),
        )
    }

    /**
     * Marcheaza cu momentul ADUNARII lotului, nu cu momentul confirmarii.
     *
     * Intre cele doua, utilizatorul poate edita. `sincronizatLa = pana` lasa
     * conditia `sincronizatLa < modificatLa` adevarata pentru acea editare,
     * deci randul ramane in outbox si pleaca la runda urmatoare.
     */
    suspend fun confirma(lot: LotSincronizare) {
        if (lot.persoane.isNotEmpty()) {
            persoane.marcheazaSincronizate(lot.persoane.map { it.id }, lot.pana)
        }
        if (lot.tratamente.isNotEmpty()) {
            tratamente.marcheazaSincronizate(lot.tratamente.map { it.id }, lot.pana)
        }
        if (lot.doze.isNotEmpty()) {
            doze.marcheazaSincronizate(lot.doze.map { it.id }, lot.pana)
        }
        if (lot.miscariStoc.isNotEmpty()) {
            miscari.marcheazaSincronizate(lot.miscariStoc.map { it.id }, lot.pana)
        }
    }

    companion object {
        /**
         * Fara limita, colectia de doze creste nelimitat si consuma cota de
         * citiri pentru date pe care nimeni nu le deschide de pe al doilea
         * telefon.
         */
        const val ZILE_FEREASTRA_SINCRONIZARE = 30L
    }
}
