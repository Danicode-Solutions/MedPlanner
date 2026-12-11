package com.medplanner.domain.prezentare

import com.medplanner.domain.model.RelatieMasa

/**
 * Eticheta relatiei cu masa, cu majuscula si diacritice. Una singura, folosita de
 * asistent si de ecranul alarmei: doua liste ar fi ajuns sa difere (si au ajuns:
 * alarma scria „Dupa masa").
 */
fun etichetaRelatieMasa(relatie: RelatieMasa): String = when (relatie) {
    RelatieMasa.INDIFERENT -> "Indiferent"
    RelatieMasa.INAINTE_MASA -> "Înainte de masă"
    RelatieMasa.IN_TIMPUL_MESEI -> "În timpul mesei"
    RelatieMasa.DUPA_MASA -> "După masă"
    RelatieMasa.PE_STOMACUL_GOL -> "Pe stomacul gol"
}
