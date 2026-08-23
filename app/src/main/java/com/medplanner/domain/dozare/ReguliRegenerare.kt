package com.medplanner.domain.dozare

import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import java.time.Instant

/**
 * Ce se schimba in baza atunci cand un tratament este creat, editat sau cand
 * orizontul de generare este extins.
 */
data class PlanRegenerare(
    val deSters: List<Doza>,
    val deAdaugat: List<OcurentaPlanificata>,
)

object ReguliRegenerare {

    /**
     * Invariantul care apara istoricul medical:
     *
     * Se sterg EXCLUSIV dozele aflate in asteptare, cu ora programata in viitor,
     * al caror moment NU mai apare in noul program.
     *
     * Orice doza cu ora programata in trecut ramane neatinsa, indiferent de stare —
     * inclusiv restantele neconfirmate, care nu expira niciodata automat.
     * Orice doza deja confirmata sau sarita ramane neatinsa, chiar daca e in viitor.
     *
     * Conditia „nu mai apare in noul program" nu e o optimizare, ci o necesitate:
     * stergerea e logica, iar randul sters ocupa in continuare indexul unic
     * (tratamentId, programatLa). Daca am sterge si am reinsera acelasi moment,
     * am intra in conflict cu propria noastra piatra funerara.
     */
    fun calculeaza(
        existente: List<Doza>,
        planificate: List<OcurentaPlanificata>,
        acum: Instant,
    ): PlanRegenerare {
        val momentePlanificate = planificate.mapTo(HashSet()) { it.instant }

        val deSters = existente.filter { doza ->
            doza.stare == StareDoza.IN_ASTEPTARE &&
                doza.programatLa.isAfter(acum) &&
                doza.programatLa !in momentePlanificate
        }

        val idDeSters = deSters.mapTo(HashSet()) { it.id }
        val momentePastrate = existente
            .filterNot { it.id in idDeSters }
            .mapTo(HashSet()) { it.programatLa }

        val deAdaugat = planificate.filter { ocurenta ->
            ocurenta.instant.isAfter(acum) && ocurenta.instant !in momentePastrate
        }

        return PlanRegenerare(deSters = deSters, deAdaugat = deAdaugat)
    }
}
