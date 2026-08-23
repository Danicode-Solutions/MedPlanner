package com.medplanner.alarm

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import java.time.Instant
import javax.inject.Inject

/**
 * Ce se intampla cand alarma suna. Separat de BroadcastReceiver ca sa fie
 * testabil pe JVM; receptorul ramane o carcasa care deleaga aici.
 */
class LogicaDeclansare @Inject constructor(
    private val servicii: ServiciiDoze,
    private val jurnal: JurnalAlarme,
) {

    suspend fun declansat(dozaId: String, planificatLa: Instant?) {
        jurnal.inregistreaza(
            tip = TipEvenimentAlarma.DECLANSATA,
            dozaId = dozaId,
            plannedAt = planificatLa,
            sursa = "ReceptorAlarma",
        )
        // Marcheaza declansarea si re-armeaza urmatoarea doza. Daca doza a fost
        // stearsa intre timp, marcarea nu face nimic, dar re-armarea tot trebuie
        // sa se intample — altfel lantul de alarme se rupe aici.
        servicii.marcheazaDeclansata(dozaId)
    }
}
