package com.medplanner.domain.prezentare

import com.medplanner.domain.model.Program
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/**
 * Tratamentul, spus intr-o fraza.
 *
 * Asta citeste utilizatorul la pasul 5 al asistentului ca sa-si dea seama daca
 * a configurat corect, si mai tarziu in fisa persoanei. Daca fraza minte,
 * greseala de configurare ramane nedescoperita pana cand cineva rateaza o doza.
 *
 * Kotlin pur, fara `Context`: textele sunt in romana, direct in cod. La o a doua
 * limba se muta in resurse impreuna cu injectarea contextului — datorie
 * consemnata, nu uitata.
 */
fun descrie(tratament: Tratament): String =
    buildList {
        add(tratament.doza)
        addAll(fragmenteProgram(tratament.program))
        fragmentTerminare(tratament)?.let(::add)
        fragmentMasa(tratament.relatieMasa)?.let(::add)
    }.joinToString(", ")

private fun fragmenteProgram(program: Program): List<String> = when (program) {
    is Program.Programat -> listOf(fragmentProgramat(program))

    is Program.Interval -> listOf(
        if (program.intervalOre == 1) "la fiecare oră"
        else "la fiecare ${cuNumar(program.intervalOre, "oră", "ore")}",
        "începând de la ${ora(program.oraAncora)}",
    )

    is Program.LaNevoie -> buildList {
        add("la nevoie")
        program.maximZilnic?.let { add("cel mult $it pe zi") }
        program.intervalMinimMinute?.let { add("la minimum ${durata(it)} distanță") }
    }
}

private fun fragmentProgramat(program: Program.Programat): String {
    val ore = "la " + enumera(program.ore.sorted().map(::ora))
    return when (program.tipar) {
        TiparZile.ZILNIC -> "zilnic $ore"

        TiparZile.ZILE_SAPTAMANA ->
            enumera(program.zileSaptamana.sortedBy { it.value }.map(::ziRepetata)) + " " + ore

        TiparZile.LA_N_ZILE -> when (val n = program.intervalZile ?: 1) {
            1 -> "zilnic $ore"
            2 -> "din două în două zile $ore"
            else -> "la fiecare ${cuNumar(n, "zi", "zile")} $ore"
        }
    }
}

private fun fragmentTerminare(tratament: Tratament): String? = when (val t = tratament.terminare) {
    is Terminare.FaraTermen -> null
    is Terminare.DupaNZile -> if (t.zile == 1) "timp de o zi" else "timp de ${cuNumar(t.zile, "zi", "zile")}"
    is Terminare.LaData -> "până la ${dataInCuvinte(t.data)}"
}

private fun fragmentMasa(relatie: RelatieMasa): String? = when (relatie) {
    RelatieMasa.INDIFERENT -> null
    RelatieMasa.INAINTE_MASA -> "înainte de masă"
    RelatieMasa.IN_TIMPUL_MESEI -> "în timpul mesei"
    RelatieMasa.DUPA_MASA -> "după masă"
    RelatieMasa.PE_STOMACUL_GOL -> "pe stomacul gol"
}

/** „08:00" · „08:00 și 20:00" · „08:00, 14:00 și 22:00" */
private fun enumera(elemente: List<String>): String = when (elemente.size) {
    0 -> ""
    1 -> elemente.single()
    else -> elemente.dropLast(1).joinToString(", ") + " și " + elemente.last()
}

private fun ora(valoare: LocalTime): String =
    "%02d:%02d".format(valoare.hour, valoare.minute)

private fun durata(minute: Int): String = when {
    minute % 60 == 0 && minute / 60 == 1 -> "o oră"
    minute % 60 == 0 -> cuNumar(minute / 60, "oră", "ore")
    else -> cuNumar(minute, "minut", "minute")
}

private fun ziRepetata(zi: DayOfWeek): String = when (zi) {
    DayOfWeek.MONDAY -> "lunea"
    DayOfWeek.TUESDAY -> "marțea"
    DayOfWeek.WEDNESDAY -> "miercurea"
    DayOfWeek.THURSDAY -> "joia"
    DayOfWeek.FRIDAY -> "vinerea"
    DayOfWeek.SATURDAY -> "sâmbăta"
    DayOfWeek.SUNDAY -> "duminica"
}

private val LUNI = listOf(
    "ianuarie", "februarie", "martie", "aprilie", "mai", "iunie",
    "iulie", "august", "septembrie", "octombrie", "noiembrie", "decembrie",
)

private fun dataInCuvinte(data: LocalDate): String =
    "${data.dayOfMonth} ${LUNI[data.monthValue - 1]}"
