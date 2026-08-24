package com.medplanner.domain.alarma

import java.time.Instant

/** O veghe armata: pentru ce doza si la ce moment se verifica daca a fost luata. */
data class VegheProgramata(
    val dozaId: String,
    val laMomentul: Instant,
)

/**
 * A doua alarma a aplicatiei, complet separata de cea de doza.
 *
 * Separata si nu o extindere a lui `ProgramatorAlarme` pentru ca invariantul din
 * 1B — „exact o alarma armata, corespunzand primei doze scadente" — trebuie sa
 * ramana adevarat cuvant cu cuvant. Doua invariante independente sunt mai usor
 * de verificat decat unul cu conditii.
 */
interface ProgramatorVeghe {
    fun armeaza(veghe: VegheProgramata)
    fun dezarmeaza()
    fun armata(): VegheProgramata?
}
