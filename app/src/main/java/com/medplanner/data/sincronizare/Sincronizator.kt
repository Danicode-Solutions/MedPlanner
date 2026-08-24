package com.medplanner.data.sincronizare

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.dao.StareSincronizareDao
import com.medplanner.data.repository.DispozitivRepository
import javax.inject.Inject
import javax.inject.Singleton

data class RaportSincronizare(
    val trimise: Int = 0,
    val primite: Int = 0,
    val aplicate: Int = 0,
    /** `null` cand runda a mers. Textul e pentru ecranul de stare, nu pentru utilizator. */
    val esec: String? = null,
    /**
     * Fals cand reincercarea n-ar ajuta — sincronizarea pur si simplu nu e
     * configurata. Lucratorul nu reia la nesfarsit un lucru care n-are cum sa
     * mearga pana cand nu intervine utilizatorul.
     */
    val meritaReincercat: Boolean = true,
)

/**
 * O runda de sincronizare.
 *
 * Ordinea e impingere, apoi extragere: celalalt telefon vede modificarile
 * noastre cu o runda mai devreme. Corectitudinea nu depinde de ordine —
 * fuziunea decide la fel in ambele sensuri — dar viteza da.
 *
 * Nimic nu arunca. Sincronizarea ruleaza dintr-un Worker de fundal, iar o
 * exceptie acolo devine o notificare de „aplicatia s-a oprit". Un esec se
 * raporteaza si se reincearca la runda urmatoare.
 */
@Singleton
class Sincronizator @Inject constructor(
    private val outbox: Outbox,
    private val aplicator: AplicatorRemote,
    private val transport: TransportSincronizare,
    private val servicii: ServiciiDoze,
    private val stare: StareSincronizareDao,
    private val dispozitive: DispozitivRepository,
) {

    suspend fun ruleaza(sursa: String): RaportSincronizare {
        // Inainte de orice: fara transport, outbox-ul nu se atinge. O impingere
        // care „reuseste" in gol ar marca randurile ca trimise si le-ar pierde.
        if (!transport.esteConfigurat) {
            return RaportSincronizare(
                esec = "sincronizarea nu e configurată",
                meritaReincercat = false,
            )
        }

        var trimise = 0

        val deTrimis = runCatching { outbox.aduna() }
            .getOrElse { return RaportSincronizare(esec = "citirea outbox-ului: ${it.message}") }

        if (!deTrimis.esteGol) {
            val impingere = runCatching {
                transport.impinge(deTrimis)
                // Confirmarea vine DUPA impingerea reusita. Altfel o cadere de
                // retea ar sterge tacut o modificare, pentru totdeauna.
                outbox.confirma(deTrimis)
            }
            if (impingere.isFailure) {
                return RaportSincronizare(esec = "impingere: ${impingere.exceptionOrNull()?.message}")
            }
            trimise = deTrimis.numarRanduri
        }

        val primit = runCatching { transport.extrage(stare.cursor()) }
            .getOrElse { return RaportSincronizare(trimise = trimise, esec = "extragere: ${it.message}") }

        val raport = runCatching { aplicator.aplica(primit) }
            .getOrElse {
                return RaportSincronizare(
                    trimise = trimise,
                    primite = primit.numarRanduri,
                    esec = "aplicare: ${it.message}",
                )
            }

        if (raport.aAtinsDoze) {
            servicii.dupaSincronizare()
        }

        // Semnul de viata pleaca la runda urmatoare, nu la asta: il scriem dupa
        // ce outbox-ul a fost deja adunat. E in regula — decalajul e de cel mult
        // un interval periodic, iar pragul dupa care un ingrijitor se alarmeaza
        // (o ora) e mult mai mare decat el.
        runCatching { dispozitive.insemneazaSincronizare() }

        return RaportSincronizare(
            trimise = trimise,
            primite = primit.numarRanduri,
            aplicate = raport.scrise,
        )
    }
}
