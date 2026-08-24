package com.medplanner.ui.istoric

import java.time.LocalDate

/**
 * Diacriticele romanesti la litera de baza, inclusiv variantele vechi cu
 * sedila (ş, ţ) alaturi de cele corecte cu virgula dedesubt (ș, ț).
 *
 * Doar formele mici: `nume.lowercase()` transforma deja o majuscula
 * diacritica in perechea ei mica, deci maparea de mai jos acopera si textul
 * scris cu majuscule.
 */
private val DIACRITICE_ROMANESTI = mapOf(
    'ă' to 'a',
    'â' to 'a',
    'î' to 'i',
    'ș' to 's',
    'ț' to 't',
    'ş' to 's',
    'ţ' to 't',
)

/**
 * Numele fisierului PDF al raportului: fara diacritice, fara spatii, cu data
 * in forma sortabila.
 *
 * Un nume de fisier cu „ș" sau spatii supravietuieste pe Android, dar se
 * sparge la primul client de e-mail mai vechi care il primeste — de-asta
 * normalizarea, nu doar o taiere brutala a caracterelor nepotrivite.
 */
internal fun numeRaport(nume: String, zi: LocalDate): String {
    val normalizat = nume
        .lowercase()
        .map { DIACRITICE_ROMANESTI[it] ?: it }
        // Doar ASCII, nu `isLetterOrDigit()`: acela accepta si „ë" sau „ł", care
        // sunt litere Unicode perfect valabile si exact genul de caracter din
        // cauza caruia normalizam numele.
        .joinToString(separator = "") { if (it in 'a'..'z' || it in '0'..'9') it.toString() else "-" }
        .replace(Regex("-+"), "-")
        .trim('-')

    return "medplanner-$normalizat-$zi.pdf"
}
