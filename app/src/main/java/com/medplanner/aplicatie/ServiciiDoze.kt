package com.medplanner.aplicatie

import com.medplanner.alarm.MotorAlarme
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Tratament
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Singurul punct prin care trec mutatiile de doze si tratamente.
 *
 * Fiecare metoda se termina cu o re-armare. Asta face invariantul „exact o
 * alarma armata, corespunzand primei doze scadente" valid prin constructie:
 * nu exista drum prin care starea sa se schimbe fara ca alarma sa fie reevaluata.
 *
 * Interfata din faza 1C apeleaza exclusiv acest strat. Un apel direct la
 * repository dintr-un ViewModel este un defect, nu o scurtatura.
 */
@Singleton
class ServiciiDoze @Inject constructor(
    private val doze: DozaRepository,
    private val tratamente: TratamentRepository,
    private val regenerator: RegeneratorDoze,
    private val motor: MotorAlarme,
    private val ceas: Ceas,
) {

    suspend fun confirma(dozaId: String, laMomentul: Instant? = null) {
        doze.confirma(dozaId, laMomentul ?: ceas.acum())
        motor.rearmeaza("confirmare")
    }

    suspend fun sari(dozaId: String) {
        doze.sari(dozaId)
        motor.rearmeaza("sarita")
    }

    suspend fun amana(dozaId: String, minute: Long) {
        doze.amana(dozaId, ceas.acum().plusSeconds(minute * 60))
        motor.rearmeaza("amanare $minute min")
    }

    suspend fun marcheazaDeclansata(dozaId: String) {
        doze.marcheazaDeclansata(dozaId)
        motor.rearmeaza("declansare")
    }

    suspend fun salveazaTratament(tratament: Tratament) {
        tratamente.salveaza(tratament)
        regenerator.regenereaza(tratament.id)
        motor.rearmeaza("editare tratament")
    }

    suspend fun stergeTratament(id: String) {
        tratamente.sterge(id)
        regenerator.regenereaza(id)
        motor.rearmeaza("stergere tratament")
    }

    /** Pornirea aplicatiei sau a telefonului: extinde orizontul, apoi re-armeaza. */
    suspend fun laPornire(sursa: String) {
        regenerator.regenereazaTot()
        motor.rearmeaza(sursa)
    }

    /** Schimbare de ora sau de fus: dozele viitoare se recalculeaza pe noul ofset. */
    suspend fun laSchimbareDeTimp(sursa: String) {
        regenerator.regenereazaTot()
        motor.rearmeaza(sursa)
    }
}
