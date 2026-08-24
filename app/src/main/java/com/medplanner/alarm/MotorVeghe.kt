package com.medplanner.alarm

import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.ProgramatorVeghe
import com.medplanner.domain.alarma.VegheProgramata
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul loc care decide ce veghe trebuie sa fie armata.
 *
 * Invariantul, verificat de InvariantVegheTest dupa fiecare mutatie:
 *
 *     Daca acest dispozitiv e ingrijitor, exista exact o veghe armata, si ea
 *     corespunde primei scadente de veghe. Daca nu e, nu exista nicio veghe.
 *
 * Nu atinge alarma de doza si nu e atins de ea. Doua motoare independente, doua
 * invariante independente.
 */
@Singleton
class MotorVeghe @Inject constructor(
    private val doze: DozaRepository,
    private val dispozitive: DispozitivRepository,
    private val programator: ProgramatorVeghe,
    private val ceas: Ceas,
) {

    suspend fun rearmeaza(sursa: String) {
        // Un telefon care nu e ingrijitor nu vegheaza pe nimeni. Verificarea sta
        // prima ca sa nu se citeasca degeaba dozele — cazul obisnuit.
        if (dispozitive.alMeu()?.esteIngrijitor != true) {
            if (programator.armata() != null) programator.dezarmeaza()
            return
        }

        val candidati = doze.deVegheat().map {
            CandidatVeghe(
                dozaId = it.doza.id,
                // Ora EFECTIVA, nu cea programata: o amanare muta si veghea.
                oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                escaladareMinute = it.escaladareMinute,
            )
        }

        val urmatoarea = urmatoareaVeghe(candidati, ceas.acum())

        if (urmatoarea == null) {
            if (programator.armata() != null) programator.dezarmeaza()
            return
        }

        val tinta = VegheProgramata(urmatoarea.dozaId, urmatoarea.vegheLa)
        if (programator.armata() == tinta) return

        programator.armeaza(tinta)
    }
}
