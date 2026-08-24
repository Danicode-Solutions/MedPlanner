@file:UseSerializers(SerializatorLocalDate::class)

package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.medplanner.data.backup.SerializatorLocalDate
import com.medplanner.domain.sincronizare.RandSincronizabil
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.LocalDate

/**
 * `@Serializable` pentru arhiva de backup. Entitatea e deja aplatizata la
 * primitive de catre persistenta, deci formatul fisierului nu depinde de
 * tipurile sigilate din domeniu. Pretul e ca o redenumire de camp schimba tacit
 * formatul — de asta exista testul care fixeaza JSON-ul unui rand.
 */
@Serializable
@Entity(tableName = "persoane")
data class PersoanaEntity(
    @PrimaryKey override val id: String,
    val gospodarieId: String,
    val nume: String,
    val dataNasterii: LocalDate?,
    val culoare: Int,
    val initiala: String,
    val note: String,
    val medicNume: String?,
    val medicTelefon: String?,
    val activa: Boolean,
    val dispozitivProprietarId: String?,
    val escaladareMinute: Int?,
    val creatLa: Long,
    override val modificatLa: Long,
    override val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
) : RandSincronizabil
