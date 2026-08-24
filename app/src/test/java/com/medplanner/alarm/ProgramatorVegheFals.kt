package com.medplanner.alarm

import com.medplanner.domain.alarma.ProgramatorVeghe
import com.medplanner.domain.alarma.VegheProgramata

/** Acelasi tipar ca ProgramatorFals, pentru a doua alarma. */
class ProgramatorVegheFals : ProgramatorVeghe {

    private var curenta: VegheProgramata? = null

    val armari = mutableListOf<VegheProgramata>()
    var dezarmari = 0
        private set

    override fun armeaza(veghe: VegheProgramata) {
        curenta = veghe
        armari += veghe
    }

    override fun dezarmeaza() {
        curenta = null
        dezarmari++
    }

    override fun armata(): VegheProgramata? = curenta

    /** Simuleaza pierderea vegherii de catre sistem, fara ca aplicatia sa afle. */
    fun simuleazaPierdere() {
        curenta = null
    }
}
