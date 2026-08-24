package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.medplanner.domain.sincronizare.RandSincronizabil
import kotlinx.serialization.Serializable

/**
 * Gospodaria — unitatea de izolare a datelor. Un dispozitiv apartine exact
 * uneia, iar regulile de securitate din 3C nu lasa pe nimeni sa citeasca in
 * afara ei.
 */
@Serializable
@Entity(tableName = "gospodarii")
data class GospodarieEntity(
    @PrimaryKey override val id: String,
    val nume: String,
    val creatDe: String,
    val creatLa: Long,
    override val modificatLa: Long,
    override val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
) : RandSincronizabil
