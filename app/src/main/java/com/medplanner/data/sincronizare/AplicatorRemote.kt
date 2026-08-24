package com.medplanner.data.sincronizare

import androidx.room.withTransaction
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.GospodarieDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.StareSincronizareDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.db.entitate.StareSincronizareEntity
import com.medplanner.domain.sincronizare.castigator
import com.medplanner.domain.sincronizare.castigatorDoza
import javax.inject.Inject
import javax.inject.Singleton

data class RaportAplicare(
    val scrise: Int,
    val respinse: Int,
    /** Sincronizatorul re-armeaza alarma numai cand e cazul. */
    val aAtinsDoze: Boolean,
)

/**
 * Fuzioneaza un lot remote in baza locala.
 *
 * Totul se intampla intr-o singura tranzactie, inclusiv avansarea cursorului.
 * Daca orice pas cade, nimic nu s-a intamplat si lotul se cere din nou. Un
 * cursor avansat peste o aplicare esuata pierde definitiv modificarile sarite.
 *
 * Ramura din mijloc a fiecarui `when` — cea care rescrie randul LOCAL cu
 * `sincronizatLa = null` — e cea care face convergenta sa se inchida, si merita
 * citita de doua ori. Un rand local care castiga fuziunea era deja marcat ca
 * trimis, deci n-ar mai pleca niciodata, iar celalalt telefon ar ramane cu
 * versiunea pierzatoare pentru totdeauna. Dar remarcarea neconditionata ar
 * trimite randurile IDENTICE inainte si inapoi la fiecare runda, la nesfarsit —
 * de aici comparatia, care ignora `sincronizatLa` fiindca e contabilitate
 * locala, nu continut.
 */
@Singleton
class AplicatorRemote @Inject constructor(
    private val baza: MedPlannerDatabase,
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val dispozitive: DispozitivDao,
    private val gospodarii: GospodarieDao,
    private val stare: StareSincronizareDao,
) {

    suspend fun aplica(lot: LotSincronizare): RaportAplicare {
        if (lot.esteGol) {
            return RaportAplicare(scrise = 0, respinse = 0, aAtinsDoze = false)
        }

        var scrise = 0
        var respinse = 0
        var aAtinsDoze = false

        baza.withTransaction {
            lot.persoane.forEach { remote ->
                val local = persoane.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        persoane.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        persoane.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.tratamente.forEach { remote ->
                val local = tratamente.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        tratamente.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        tratamente.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.doze.forEach { remote ->
                val local = doze.dupaIdInclusivSters(remote.id)
                when {
                    castigatorDoza(local, remote) === remote -> {
                        doze.insereaza(listOf(remote.copy(sincronizatLa = remote.modificatLa)))
                        scrise++
                        aAtinsDoze = true
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        doze.insereaza(listOf(local.copy(sincronizatLa = null)))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.miscariStoc.forEach { remote ->
                val local = miscari.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        miscari.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        miscari.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.dispozitive.forEach { remote ->
                val local = dispozitive.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        dispozitive.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        dispozitive.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            lot.gospodarii.forEach { remote ->
                val local = gospodarii.dupaIdInclusivSters(remote.id)
                when {
                    castigator(local, remote) === remote -> {
                        gospodarii.insereaza(remote.copy(sincronizatLa = remote.modificatLa))
                        scrise++
                    }
                    local != null &&
                        local.copy(sincronizatLa = null) != remote.copy(sincronizatLa = null) -> {
                        gospodarii.insereaza(local.copy(sincronizatLa = null))
                        respinse++
                    }
                    else -> respinse++
                }
            }

            // In aceeasi tranzactie, deliberat. Valoarea vine de la transport:
            // vezi comentariul de pe `LotSincronizare.cursorNou`.
            if (lot.cursorNou > 0L) {
                stare.scrie(
                    StareSincronizareEntity(
                        id = StareSincronizareEntity.RAND_UNIC,
                        cursor = maxOf(stare.cursor(), lot.cursorNou),
                        ultimaRunda = lot.pana.takeIf { it > 0L },
                    )
                )
            }
        }

        return RaportAplicare(scrise, respinse, aAtinsDoze)
    }
}
