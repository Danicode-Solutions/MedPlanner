package com.medplanner.data.db

import androidx.room.TypeConverter
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class Convertoare {

    @TypeConverter fun dinLocalDate(valoare: LocalDate?): Long? = valoare?.toEpochDay()
    @TypeConverter fun spreLocalDate(valoare: Long?): LocalDate? = valoare?.let(LocalDate::ofEpochDay)

    @TypeConverter fun dinLocalTime(valoare: LocalTime?): Int? = valoare?.toSecondOfDay()
    @TypeConverter fun spreLocalTime(valoare: Int?): LocalTime? =
        valoare?.let { LocalTime.ofSecondOfDay(it.toLong()) }

    @TypeConverter fun dinLocalDateTime(valoare: LocalDateTime?): String? = valoare?.toString()
    @TypeConverter fun spreLocalDateTime(valoare: String?): LocalDateTime? = valoare?.let(LocalDateTime::parse)

    @TypeConverter fun dinInstant(valoare: Instant?): Long? = valoare?.toEpochMilli()
    @TypeConverter fun spreInstant(valoare: Long?): Instant? = valoare?.let(Instant::ofEpochMilli)

    @TypeConverter
    fun dinListaOre(valoare: List<LocalTime>?): String? =
        valoare?.joinToString(SEPARATOR) { it.toSecondOfDay().toString() }

    @TypeConverter
    fun spreListaOre(valoare: String?): List<LocalTime>? = when {
        valoare == null -> null
        valoare.isEmpty() -> emptyList()
        else -> valoare.split(SEPARATOR).map { LocalTime.ofSecondOfDay(it.toLong()) }
    }

    @TypeConverter
    fun dinZileSaptamana(valoare: Set<DayOfWeek>?): String? =
        valoare?.sortedBy { it.value }?.joinToString(SEPARATOR) { it.value.toString() }

    @TypeConverter
    fun spreZileSaptamana(valoare: String?): Set<DayOfWeek>? = when {
        valoare == null -> null
        valoare.isEmpty() -> emptySet()
        else -> valoare.split(SEPARATOR).map { DayOfWeek.of(it.toInt()) }.toSet()
    }

    private companion object {
        const val SEPARATOR = ","
    }
}
