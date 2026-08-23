package com.medplanner.alarm

import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.domain.Ceas
import java.time.Duration
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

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

    suspend fun evenimente(deAcum: Duration): List<EvenimentAlarmaEntity> =
        dao.de(ceas.acum().minus(deAcum).toEpochMilli())
}
