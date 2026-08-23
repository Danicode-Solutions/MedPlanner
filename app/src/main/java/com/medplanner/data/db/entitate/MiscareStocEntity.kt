package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.domain.model.MotivStoc
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "miscari_stoc", indices = [Index("tratamentId")])
data class MiscareStocEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val delta: Double,
    val motiv: MotivStoc,
    val dozaId: String?,
    val laData: Long,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
