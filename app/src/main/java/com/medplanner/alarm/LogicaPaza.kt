package com.medplanner.alarm

import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.alarma.AlarmaProgramata
import com.medplanner.domain.alarma.ProgramatorAlarme
import java.time.Duration
import javax.inject.Inject

/**
 * O doza ratata acum zece minute merita inca o alarma. Una ratata acum trei ore
 * nu — sunetul nu mai ajuta pe nimeni la ora aceea, dar restanta ramane vizibila.
 */
const val FEREASTRA_SUNARE_INTARZIATA_MINUTE = 30L

data class RaportPaza(
    val alarmaReparata: Boolean,
    val ratateGasite: Int,
    val deSunatAcum: List<String>,
)

class LogicaPaza @Inject constructor(
    private val doze: DozaRepository,
    private val programator: ProgramatorAlarme,
    private val motor: MotorAlarme,
    private val jurnal: JurnalAlarme,
    private val ceas: Ceas,
) {

    suspend fun verificaSiRepara(): RaportPaza {
        val urmatoarea = doze.urmatoareaScadenta()
        val tinta = urmatoarea?.let { AlarmaProgramata(it.id, it.oraEfectiva) }
        val armata = programator.armata()

        val trebuieReparata = armata != tinta
        if (trebuieReparata) {
            jurnal.inregistreaza(
                tip = TipEvenimentAlarma.RATATA_REPARATA,
                dozaId = tinta?.dozaId,
                plannedAt = tinta?.laMomentul,
                sursa = "caine de paza",
            )
            motor.rearmeaza("caine de paza")
        }

        val ratate = doze.ratateNedeclansate()
        val prag = ceas.acum().minus(Duration.ofMinutes(FEREASTRA_SUNARE_INTARZIATA_MINUTE))
        val deSunat = ratate.filter { it.oraEfectiva.isAfter(prag) }.map { it.id }

        return RaportPaza(
            alarmaReparata = trebuieReparata,
            ratateGasite = ratate.size,
            deSunatAcum = deSunat,
        )
    }
}
