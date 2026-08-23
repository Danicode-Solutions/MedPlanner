package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Jurnal de diagnostic, strict local. Nu se sincronizeaza niciodata
 * si nu poarta campurile comune de sincronizare.
 */
@Entity(tableName = "evenimente_alarma", indices = [Index("actualAt")])
data class EvenimentAlarmaEntity(
    @PrimaryKey val id: String,
    val dozaId: String?,
    val tip: TipEvenimentAlarma,
    val plannedAt: Long?,
    val actualAt: Long,
    val deltaMs: Long?,
    val sursa: String,
)
