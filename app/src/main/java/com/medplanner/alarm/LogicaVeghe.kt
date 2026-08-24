package com.medplanner.alarm

import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.Ceas
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.textEscaladare
import com.medplanner.domain.escaladare.vegheScadente
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

data class AlertaEscaladare(val dozaId: String, val text: String)

/**
 * Ce se intampla cand veghea suna. Separat de BroadcastReceiver ca sa fie
 * testabil pe JVM; receptorul ramane o carcasa care deleaga aici.
 */
class LogicaVeghe @Inject constructor(
    private val doze: DozaRepository,
    private val dispozitive: DispozitivRepository,
    private val motorVeghe: MotorVeghe,
    private val ceas: Ceas,
) {

    suspend fun declansat(): List<AlertaEscaladare> {
        // Un telefon care intre timp a renuntat la rol nu mai afiseaza nimic.
        // Fara verificarea asta ar continua sa alerteze pana la repornire.
        if (dispozitive.alMeu()?.esteIngrijitor != true) {
            motorVeghe.rearmeaza("veghe declansata")
            return emptyList()
        }

        val acum = ceas.acum()

        // `deVegheat` intoarce numai doze IN_ASTEPTARE. O doza confirmata sau
        // sarita intre armare si declansare pur si simplu nu mai apare, deci
        // veghea se stinge fara sa afiseze nimic — exact ce cere spec 15.8.
        val candidati = doze.deVegheat()

        val alerte = vegheScadente(
            candidati.map {
                CandidatVeghe(
                    dozaId = it.doza.id,
                    oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                    escaladareMinute = it.escaladareMinute,
                )
            },
            acum,
        ).mapNotNull { scadenta ->
            val context = candidati.firstOrNull { it.doza.id == scadenta.dozaId }
                ?: return@mapNotNull null

            AlertaEscaladare(
                dozaId = scadenta.dozaId,
                text = textEscaladare(
                    numePersoana = context.numePersoana,
                    denumire = context.denumire,
                    oraDoza = context.doza.programatLocal.toLocalTime(),
                    minuteDeLaSincronizare = context.ultimaSincronizareProprietar?.let {
                        Duration.between(Instant.ofEpochMilli(it), acum).toMinutes()
                    },
                ),
            )
        }

        // Lantul de veghi continua, exact ca lantul de alarme din 1B. Chiar si
        // cand nu s-a afisat nimic: urmatoarea doza tot trebuie vegheata.
        motorVeghe.rearmeaza("veghe declansata")

        return alerte
    }
}
