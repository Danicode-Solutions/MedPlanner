package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

@Entity(tableName = "persoane")
data class PersoanaEntity(
    @PrimaryKey val id: String,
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
    val modificatLa: Long,
    val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
)
