package com.medplanner.data

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.TransportSincronizare

/**
 * Un Firestore in miniatura.
 *
 * Fiecare scriere primeste urmatoarea secventa, ca `updateTime`. Extragerea
 * intoarce tot ce are secventa mai mare decat cursorul cerut. Cloud-ul NU
 * fuzioneaza — ultima scriere primita ramane —, exact ca Firestore; convergenta
 * e treaba dispozitivelor.
 */
class CloudFals {

    private var secventa = 0L
    private val persoane = mutableMapOf<String, Pair<Long, PersoanaEntity>>()
    private val tratamente = mutableMapOf<String, Pair<Long, TratamentEntity>>()
    private val doze = mutableMapOf<String, Pair<Long, DozaEntity>>()
    private val miscari = mutableMapOf<String, Pair<Long, MiscareStocEntity>>()

    var offline = false

    fun transport(): TransportSincronizare = object : TransportSincronizare {

        override suspend fun impinge(lot: LotSincronizare) {
            if (offline) error("fara retea")
            lot.persoane.forEach { persoane[it.id] = ++secventa to it }
            lot.tratamente.forEach { tratamente[it.id] = ++secventa to it }
            lot.doze.forEach { doze[it.id] = ++secventa to it }
            lot.miscariStoc.forEach { miscari[it.id] = ++secventa to it }
        }

        override suspend fun extrage(dupaCursor: Long): LotSincronizare {
            if (offline) error("fara retea")

            val persoaneNoi = persoane.values.filter { it.first > dupaCursor }
            val tratamenteNoi = tratamente.values.filter { it.first > dupaCursor }
            val dozeNoi = doze.values.filter { it.first > dupaCursor }
            val miscariNoi = miscari.values.filter { it.first > dupaCursor }

            val maxim = (persoaneNoi + tratamenteNoi + dozeNoi + miscariNoi)
                .maxOfOrNull { it.first } ?: dupaCursor

            return LotSincronizare(
                persoane = persoaneNoi.map { it.second },
                tratamente = tratamenteNoi.map { it.second },
                doze = dozeNoi.map { it.second },
                miscariStoc = miscariNoi.map { it.second },
                cursorNou = maxim,
            )
        }
    }
}
