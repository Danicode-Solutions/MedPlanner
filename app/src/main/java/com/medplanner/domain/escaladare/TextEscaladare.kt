package com.medplanner.domain.escaladare

import com.medplanner.domain.prezentare.cuNumar
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FORMAT_ORA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ro"))

/**
 * Peste cat timp fara sincronizare devine tacerea telefonului suspecta.
 *
 * Runda periodica e la 15 minute, deci o ora fara nicio sincronizare reusita e
 * clar anormal. Un prag mai mic ar produce alerte de „telefon mort" la fiecare
 * drum cu metroul.
 */
const val PRAG_NESINCRONIZAT_MINUTE = 60L

/**
 * Alerta de escaladare, in una din cele doua formulari din spec, sectiunea 15.8.
 *
 * Distinctia nu e cosmetica: „nu a confirmat" cere sa suni si sa intrebi de
 * pastila, „telefonul nu s-a sincronizat" cere sa suni si sa intrebi de telefon.
 * O baterie descarcata si o doza ratata cer reactii diferite.
 *
 * `minuteDeLaSincronizare` e `null` cand persoana n-are dispozitiv propriu —
 * cazul cel mai frecvent, in care mama nu are telefon si dozele ei stau pe
 * telefonul fiului. Atunci nu exista nicio sincronizare de asteptat, deci
 * absenta ei nu spune nimic.
 */
fun textEscaladare(
    numePersoana: String,
    denumire: String,
    oraDoza: LocalTime,
    minuteDeLaSincronizare: Long?,
): String {
    val ora = FORMAT_ORA.format(oraDoza)

    if (minuteDeLaSincronizare != null && minuteDeLaSincronizare > PRAG_NESINCRONIZAT_MINUTE) {
        return "Telefonul ${laGenitiv(numePersoana)} nu s-a sincronizat de " +
            "${durata(minuteDeLaSincronizare)}. $denumire de la $ora este neconfirmată."
    }

    return "$numePersoana nu a confirmat $denumire de la $ora."
}

/**
 * „Maria" → „Mariei". Regula acopera numele feminine in -a, care sunt cazul
 * comun; restul raman neschimbate, ceea ce da „Telefonul Ion" — stangaci, dar
 * de inteles, si mai bun decat o lista de exceptii care greseste altfel.
 */
private fun laGenitiv(nume: String): String =
    if (nume.endsWith("a")) nume.dropLast(1) + "ei" else nume

private fun durata(minute: Long): String = when {
    minute < 60L -> "$minute min"
    minute < 60L * 24L -> {
        val ore = minute / 60L
        val rest = minute % 60L
        if (rest == 0L) "$ore h" else "$ore h $rest min"
    }
    else -> {
        val zile = minute / (60L * 24L)
        cuNumar(zile.toInt(), "zi", "zile")
    }
}
