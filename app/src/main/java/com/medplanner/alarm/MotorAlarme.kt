package com.medplanner.alarm

import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul loc care decide ce alarma trebuie sa fie armata.
 *
 * Invariantul pe care il mentine, verificat de InvariantAlarmaTest dupa fiecare
 * mutatie posibila:
 *
 *     Exista exact o alarma armata, si ea corespunde primei doze scadente.
 */
@Singleton
class MotorAlarme @Inject constructor(
    private val doze: DozaRepository,
    private val programator: ProgramatorAlarme,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    /**
     * @param fortat re-armeaza si cand alarma potrivita e deja armata. Folosit cand
     *   s-a schimbat felul in care se poate arma (permisiunea de alarme exacte tocmai
     *   acordata), nu ce trebuie armat.
     */
    suspend fun rearmeaza(sursa: String, fortat: Boolean = false) {
        val urmatoarea = doze.urmatoareaScadenta()

        if (urmatoarea == null) {
            if (programator.armata() != null) {
                programator.dezarmeaza()
                jurnal.inregistreaza(TipEvenimentAlarma.REPROGRAMATA, plannedAt = null, sursa = sursa)
            }
            return
        }

        val tinta = AlarmaProgramata(urmatoarea.id, urmatoarea.oraEfectiva)
        if (!fortat && programator.armata() == tinta) return

        programator.armeaza(tinta)
        jurnal.inregistreaza(
            tip = TipEvenimentAlarma.ARMATA,
            dozaId = tinta.dozaId,
            plannedAt = tinta.laMomentul,
            sursa = sursa,
        )
    }
}
