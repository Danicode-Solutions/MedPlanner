package com.medplanner.ui.comun

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val RO: Locale = Locale.forLanguageTag("ro")
private val FORMAT_ORA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", RO)
private val FORMAT_ZI: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", RO)

/** Mereu doua cifre: coloana de ore trebuie sa se alinieze vizual. */
fun oraScurta(ora: LocalTime): String = FORMAT_ORA.format(ora)

fun ziRelativa(data: LocalDate, azi: LocalDate): String = when (data) {
    azi -> "Azi"
    azi.minusDays(1) -> "Ieri"
    azi.plusDays(1) -> "Mâine"
    else -> FORMAT_ZI.format(data)
}

/** „miercuri, 10 decembrie" — pentru subtitlul antetului. */
fun dataLunga(data: LocalDate): String = FORMAT_ZI.format(data)

/** „peste 1 h 30 min", „peste 20 min", „acum". */
fun durataPanaLa(minute: Long): String = when {
    minute <= 0L -> "acum"
    minute < 60L -> "peste $minute min"
    minute % 60L == 0L -> "peste ${minute / 60} h"
    else -> "peste ${minute / 60} h ${minute % 60} min"
}
