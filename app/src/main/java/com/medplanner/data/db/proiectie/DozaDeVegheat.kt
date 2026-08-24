package com.medplanner.data.db.proiectie

import androidx.room.Embedded
import com.medplanner.data.db.entitate.DozaEntity

/**
 * O doza in asteptare a unei persoane cu escaladare configurata, cu tot ce
 * trebuie ca sa se scrie alerta.
 *
 * `ultimaSincronizareProprietar` vine din LEFT JOIN pe dispozitive si e `null`
 * cand persoana n-are dispozitiv propriu sau cand acel dispozitiv nu s-a
 * sincronizat niciodata. Distinctia dintre cele doua formulari ale alertei se
 * face pe ea.
 */
data class DozaDeVegheat(
    @Embedded val doza: DozaEntity,
    val numePersoana: String,
    val denumire: String,
    val escaladareMinute: Int,
    val dispozitivProprietarId: String?,
    val ultimaSincronizareProprietar: Long?,
)
