@file:UseSerializers(SerializatorLocalDateTime::class)

package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.data.backup.SerializatorLocalDateTime
import com.medplanner.domain.model.StareDoza
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDateTime

@Serializable
@Entity(
    tableName = "doze",
    indices = [
        Index(value = ["tratamentId", "programatLa"], unique = true),
        Index("persoanaId"),
        Index("programatLa"),
    ],
)
data class DozaEntity(
    @PrimaryKey val id: String,
    val gospodarieId: String,
    val tratamentId: String,
    val persoanaId: String,
    /** Milisecunde epocale. Coloana e Long direct, nu Instant, ca sa poata fi comparata in SQL. */
    val programatLa: Long,
    val programatLocal: LocalDateTime,
    val stare: StareDoza,
    val amanatPanaLa: Long?,
    val numarAmanari: Int,
    val declansatLa: Long?,
    val confirmatLa: Long?,
    val nota: String?,
    val creatLa: Long,
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
