package com.medplanner.alarm

import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.domain.Ceas
import java.time.Duration
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

/** Sub un minut intarziere se considera „la timp". Peste, utilizatorul observa. */
const val TOLERANTA_LA_TIMP_MS = 60_000L

data class RezumatSanatate(
    val declansate: Int,
    val laTimp: Int,
    val intarziate: Int,
    val recuperate: Int,
    val intarziereMaximaMs: Long?,
)

class JurnalAlarme @Inject constructor(
    private val dao: EvenimentAlarmaDao,
    private val ceas: Ceas,
) {
    suspend fun inregistreaza(
        tip: TipEvenimentAlarma,
        dozaId: String? = null,
        plannedAt: Instant? = null,
        sursa: String,
    ) {
        val acum = ceas.acum()
        dao.insereaza(
            EvenimentAlarmaEntity(
                id = UUID.randomUUID().toString(),
                dozaId = dozaId,
                tip = tip,
                plannedAt = plannedAt?.toEpochMilli(),
                actualAt = acum.toEpochMilli(),
                deltaMs = plannedAt?.let { acum.toEpochMilli() - it.toEpochMilli() },
                sursa = sursa,
            )
        )
    }

    /**
     * Evenimentele reale. Probele auto-testului sunt excluse: doua probe rulate
     * seara ar aparea a doua zi ca doua alarme reale perfecte, iar ecranul de
     * sanatate ar minti in directia linistitoare — cel mai prost fel de a minti.
     */
    suspend fun evenimente(deAcum: Duration): List<EvenimentAlarmaEntity> =
        evenimenteBrute(deAcum).filterNot { it.sursa == SURSA_AUTOTEST }

    /** Inclusiv probele. Folosit doar de [AutoTestAlarme]. */
    suspend fun evenimenteBrute(deAcum: Duration): List<EvenimentAlarmaEntity> =
        dao.de(ceas.acum().minus(deAcum).toEpochMilli())

    suspend fun rezumat(deAcum: Duration): RezumatSanatate {
        val toate = evenimente(deAcum)
        val declansari = toate.filter { it.tip == TipEvenimentAlarma.DECLANSATA }
        val intarzieri = declansari.mapNotNull { it.deltaMs }

        return RezumatSanatate(
            declansate = declansari.size,
            laTimp = intarzieri.count { it <= TOLERANTA_LA_TIMP_MS },
            intarziate = intarzieri.count { it > TOLERANTA_LA_TIMP_MS },
            recuperate = toate.count { it.tip == TipEvenimentAlarma.RATATA_REPARATA },
            intarziereMaximaMs = intarzieri.maxOrNull(),
        )
    }

    /** Jurnalul se pastreaza 30 de zile. Singura stergere fizica din tot proiectul. */
    suspend fun curata() {
        dao.curata(ceas.acum().minus(Duration.ofDays(30)).toEpochMilli())
    }
}
