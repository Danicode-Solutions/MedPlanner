package com.medplanner.alarm

import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.RelatieMasa
import java.time.Duration
import javax.inject.Inject

data class ContinutAlarma(
    val dozaIds: List<String>,
    val titlu: String,
    val randuri: List<RandAlarma>,
)

/**
 * Un rand de pe ecranul de alarma: ce scrie si, daca exista, poza cutiei.
 *
 * Un tip in loc de doua liste paralele — la doua liste, o desincronizare intre
 * ele ar pune poza gresita langa medicamentul gresit, iar asta e exact opusul
 * scopului pentru care exista poza.
 */
data class RandAlarma(val text: String, val pozaCale: String?)

/** Fereastra in care doua doze se considera „la aceeasi ora". */
private val TOLERANTA_SIMULTANE: Duration = Duration.ofSeconds(60)

class PregatireAlarma @Inject constructor(
    private val doze: DozaRepository,
    private val persoane: PersoanaRepository,
    private val tratamente: TratamentRepository,
) {

    suspend fun continut(dozaId: String): ContinutAlarma? {
        val grup = doze.simultaneCu(dozaId, TOLERANTA_SIMULTANE)
        if (grup.isEmpty()) return null

        val randuri = grup.map { doza ->
            val tratament = tratamente.dupaId(doza.tratamentId)
            val persoana = persoane.dupaId(doza.persoanaId)
            val text = buildString {
                persoana?.let { append(it.nume).append(" — ") }
                append(tratament?.denumire ?: "Medicament")
                tratament?.doza?.let { append(", ").append(it) }
                tratament?.relatieMasa
                    ?.takeIf { it != RelatieMasa.INDIFERENT }
                    ?.let { append(" · ").append(etichetaMasa(it)) }
            }
            RandAlarma(text = text, pozaCale = tratament?.pozaCale)
        }

        val titlu = if (grup.size == 1) "Este ora medicamentului" else "${grup.size} medicamente"

        return ContinutAlarma(
            dozaIds = grup.map { it.id },
            titlu = titlu,
            randuri = randuri,
        )
    }

    private fun etichetaMasa(relatie: RelatieMasa): String = when (relatie) {
        RelatieMasa.INDIFERENT -> ""
        RelatieMasa.INAINTE_MASA -> "Inainte de masa"
        RelatieMasa.IN_TIMPUL_MESEI -> "In timpul mesei"
        RelatieMasa.DUPA_MASA -> "Dupa masa"
        RelatieMasa.PE_STOMACUL_GOL -> "Pe stomacul gol"
    }
}
