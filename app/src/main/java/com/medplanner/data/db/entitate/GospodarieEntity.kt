package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Gospodaria — unitatea de izolare a datelor. Un dispozitiv apartine exact
 * uneia, iar regulile de securitate din 3C nu lasa pe nimeni sa citeasca in
 * afara ei.
 */
@Serializable
@Entity(tableName = "gospodarii")
data class GospodarieEntity(
    @PrimaryKey val id: String,
    val nume: String,
    val creatDe: String,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
