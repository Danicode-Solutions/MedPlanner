package com.medplanner.alarm

import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme

/**
 * Programator in memorie. Retine si istoricul apelurilor, ca testele sa poata
 * verifica nu doar starea finala, ci si ca nu s-a re-armat inutil.
 */
class ProgramatorFals : ProgramatorAlarme {

    private var curenta: AlarmaProgramata? = null

    val armari = mutableListOf<AlarmaProgramata>()
    var dezarmari = 0
        private set

    override fun armeaza(alarma: AlarmaProgramata) {
        curenta = alarma
        armari += alarma
    }

    override fun dezarmeaza() {
        curenta = null
        dezarmari++
    }

    override fun armata(): AlarmaProgramata? = curenta

    /** Simuleaza pierderea alarmei de catre sistem, fara ca aplicatia sa afle. */
    fun simuleazaPierdere() {
        curenta = null
    }
}
