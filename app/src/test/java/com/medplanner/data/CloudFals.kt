package com.medplanner.data

import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.GospodarieEntity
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
    private val dispozitive = mutableMapOf<String, Pair<Long, DispozitivEntity>>()
    private val gospodarii = mutableMapOf<String, Pair<Long, GospodarieEntity>>()

    var offline = false

    fun transport(): TransportSincronizare = object : TransportSincronizare {

        override suspend fun impinge(lot: LotSincronizare) {
            if (offline) error("fara retea")
            lot.persoane.forEach { persoane[it.id] = ++secventa to it }
            lot.tratamente.forEach { tratamente[it.id] = ++secventa to it }
            lot.doze.forEach { doze[it.id] = ++secventa to it }
            lot.miscariStoc.forEach { miscari[it.id] = ++secventa to it }
            lot.dispozitive.forEach { dispozitive[it.id] = ++secventa to it }
            lot.gospodarii.forEach { gospodarii[it.id] = ++secventa to it }
        }

        override suspend fun extrage(dupaCursor: Long): LotSincronizare {
            if (offline) error("fara retea")

            val persoaneNoi = persoane.values.filter { it.first > dupaCursor }
            val tratamenteNoi = tratamente.values.filter { it.first > dupaCursor }
            val dozeNoi = doze.values.filter { it.first > dupaCursor }
            val miscariNoi = miscari.values.filter { it.first > dupaCursor }
            val dispozitiveNoi = dispozitive.values.filter { it.first > dupaCursor }
            val gospodariiNoi = gospodarii.values.filter { it.first > dupaCursor }

            val maxim = listOf(
                persoaneNoi.maxOfOrNull { it.first },
                tratamenteNoi.maxOfOrNull { it.first },
                dozeNoi.maxOfOrNull { it.first },
                miscariNoi.maxOfOrNull { it.first },
                dispozitiveNoi.maxOfOrNull { it.first },
                gospodariiNoi.maxOfOrNull { it.first },
            ).filterNotNull().maxOrNull() ?: dupaCursor

            return LotSincronizare(
                persoane = persoaneNoi.map { it.second },
                tratamente = tratamenteNoi.map { it.second },
                doze = dozeNoi.map { it.second },
                miscariStoc = miscariNoi.map { it.second },
                dispozitive = dispozitiveNoi.map { it.second },
                gospodarii = gospodariiNoi.map { it.second },
                cursorNou = maxim,
            )
        }
    }
}
