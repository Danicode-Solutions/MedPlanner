package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.domain.sincronizare.RandSincronizabil
import kotlinx.serialization.Serializable

/**
 * Un telefon din gospodarie.
 *
 * `ultimulSemnDeViata` e ce face diferenta, in faza 3B, intre „Maria nu a
 * confirmat" si „telefonul Mariei nu s-a sincronizat de trei ore". O baterie
 * descarcata si o doza ratata cer reactii diferite.
 */
@Serializable
@Entity(tableName = "dispozitive", indices = [Index("gospodarieId")])
data class DispozitivEntity(
    @PrimaryKey override val id: String,
    val gospodarieId: String,
    val nume: String,
    val tokenFCM: String?,
    val esteIngrijitor: Boolean,
    val ultimaSincronizare: Long?,
    val ultimulSemnDeViata: Long?,
    val creatLa: Long,
    override val modificatLa: Long,
    override val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
) : RandSincronizabil
