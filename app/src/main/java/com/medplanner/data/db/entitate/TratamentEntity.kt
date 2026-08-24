@file:UseSerializers(
    SerializatorLocalDate::class,
    SerializatorLocalTime::class,
    SerializatorDayOfWeek::class,
)

package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.medplanner.data.backup.SerializatorDayOfWeek
import com.medplanner.data.backup.SerializatorLocalDate
import com.medplanner.data.backup.SerializatorLocalTime
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.sincronizare.RandSincronizabil
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

@Serializable
@Entity(
    tableName = "tratamente",
    indices = [Index("persoanaId"), Index("activ")],
)
data class TratamentEntity(
    @PrimaryKey override val id: String,
    val gospodarieId: String,
    val persoanaId: String,
    val denumire: String,
    val doza: String,
    val forma: FormaMedicament,
    val pozaCale: String?,
    val note: String?,
    val relatieMasa: RelatieMasa,
    val dataStart: LocalDate,

    // Terminare aplatizata
    val tipTerminare: TipTerminare,
    val dataStop: LocalDate?,
    val numarZile: Int?,

    // Program aplatizat
    val tipProgram: TipProgram,
    val ore: List<LocalTime>?,
    val tiparZile: TiparZile?,
    val zileSaptamana: Set<DayOfWeek>?,
    val intervalZile: Int?,
    val oraAncora: LocalTime?,
    val intervalOre: Int?,
    val intervalMinimMinute: Int?,
    val maximZilnic: Int?,

    val stocCurent: Double?,
    val unitatePeDoza: Double,
    val pragZile: Int?,
    val activ: Boolean,
    val creatLa: Long,
    override val modificatLa: Long,
    override val dispozitivOrigine: String,
    val sters: Boolean,
    val sincronizatLa: Long?,
) : RandSincronizabil
