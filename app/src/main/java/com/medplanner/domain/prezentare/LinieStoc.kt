package com.medplanner.domain.prezentare

import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Tratament
import com.medplanner.domain.stoc.CalculStoc
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.floor

/**
 * Linia de stoc de pe cardul tratamentului: cat a ramas si cat mai ajunge.
 *
 * „Stoc: 19 comprimate · ajunge 9 zile". `null` cand stocul nu e urmarit — linia
 * nu apare, ca sa nu sugereze un stoc de zero. Zilele se rotunjesc in jos: e mai
 * bine sa afli cu o zi prea devreme ca se termina, decat cu o zi prea tarziu.
 * La tratamentele „la nevoie" consumul nu se poate estima, deci apare doar stocul.
 */
fun liniaDeStoc(tratament: Tratament): String? {
    val brut = tratament.stocCurent?.takeIf { it.isFinite() } ?: return null
    // Scaderile repetate de 0,1 lasa resturi binare (19,799999999999997): doua
    // zecimale sunt de ajuns pentru un stoc de pastile.
    val stoc = BigDecimal.valueOf(brut).setScale(2, RoundingMode.HALF_UP).toDouble()
    if (stoc <= 0.0) return "Stoc epuizat"

    val cantitate = "Stoc: ${cantitateCuUnitate(stoc, tratament.forma)}"
    // Un tratament oprit nu consuma nimic: o estimare de zile ar minti.
    if (!tratament.activ) return cantitate
    val zile = CalculStoc.zileRamase(tratament)?.takeIf { it.isFinite() } ?: return cantitate

    // Epsilon: 0,3 / 0,1 da 2,9999999999999996 in virgula mobila, nu 3 zile.
    val ajunge = when (val intregi = floor(zile + 1e-9).toInt()) {
        0 -> "ajunge mai puțin de o zi"
        1 -> "ajunge 1 zi"
        else -> "ajunge ${if (cuDe(intregi)) "$intregi de zile" else "$intregi zile"}"
    }
    return "$cantitate · $ajunge"
}

/** „1 comprimat", „19 comprimate", „20 de comprimate", „12,5 comprimate". */
private fun cantitateCuUnitate(stoc: Double, forma: FormaMedicament): String {
    val (singular, plural) = unitate(forma)
    val intreg = stoc % 1.0 == 0.0
    val numar = if (intreg) stoc.toLong().toString()
    else BigDecimal.valueOf(stoc).stripTrailingZeros().toPlainString().replace('.', ',')

    return when {
        stoc == 1.0 -> "1 $singular"
        intreg && cuDe(stoc.toLong().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) -> "$numar de $plural"
        else -> "$numar $plural"
    }
}

/** Substantivul stocului, dupa forma: perechea (singular, plural). */
private fun unitate(forma: FormaMedicament): Pair<String, String> = when (forma) {
    FormaMedicament.PASTILA -> "comprimat" to "comprimate"
    FormaMedicament.CAPSULA -> "capsulă" to "capsule"
    FormaMedicament.PICATURI -> "picătură" to "picături"
    FormaMedicament.INJECTIE -> "injecție" to "injecții"
    FormaMedicament.PLASTURE -> "plasture" to "plasturi"
    FormaMedicament.SIROP, FormaMedicament.INHALATOR -> "doză" to "doze"
    FormaMedicament.ALTA -> "unitate" to "unități"
}
