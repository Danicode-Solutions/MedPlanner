package com.medplanner.data.db.proiectie

import androidx.room.Embedded
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.RelatieMasa

/**
 * O doza impreuna cu ce trebuie afisat langa ea.
 *
 * Ecranul Azi arata, pentru fiecare doza, numele persoanei si denumirea
 * medicamentului. Cu interogari separate ar insemna N+1 accesari pentru un
 * ecran care se reimprospateaza la fiecare confirmare.
 */
data class DozaCuContext(
    @Embedded val doza: DozaEntity,
    val denumire: String,
    val dozaText: String,
    val relatieMasa: RelatieMasa,
    val numePersoana: String,
    val initiala: String,
    val culoare: Int,
)
