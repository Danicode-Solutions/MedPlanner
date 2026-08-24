package com.medplanner.data.sincronizare

import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.GospodarieDao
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
    private val dispozitive: DispozitivDao,
    private val gospodarii: GospodarieDao,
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
            dispozitive = dispozitive.deTrimis(),
            gospodarii = gospodarii.deTrimis(),
            pana = acum.toEpochMilli(),
        )
    }

    /**
     * Marcheaza fiecare rand la propria lui versiune, nu la un moment de ceas.
     *
     * Prima varianta marca cu momentul adunarii lotului. Asta lasa un rand al
     * carui `modificatLa` e mai NOU decat ceasul — dupa o corectie NTP sau o
     * schimbare de fus care da ceasul inapoi — blocat pentru totdeauna in
     * outbox: `sincronizatLa < modificatLa` ramane adevarat la fiecare runda,
     * randul se retrimite mereu, iar doua telefoane se cearta la nesfarsit.
     * Testul cu doua dispozitive a prins exact asta.
     *
     * Conditia `modificatLa = :modificatLaTrimis` pastreaza intentia originala
     * fara sa depinda de ceas: daca utilizatorul a editat intre adunare si
     * confirmare, versiunea nu se mai potriveste si randul ramane de trimis.
     */
    suspend fun confirma(lot: LotSincronizare) {
        lot.persoane.forEach { persoane.marcheazaSincronizat(it.id, it.modificatLa) }
        lot.tratamente.forEach { tratamente.marcheazaSincronizat(it.id, it.modificatLa) }
        lot.doze.forEach { doze.marcheazaSincronizat(it.id, it.modificatLa) }
        lot.miscariStoc.forEach { miscari.marcheazaSincronizat(it.id, it.modificatLa) }
        lot.dispozitive.forEach { dispozitive.marcheazaSincronizat(it.id, it.modificatLa) }
        lot.gospodarii.forEach { gospodarii.marcheazaSincronizat(it.id, it.modificatLa) }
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
