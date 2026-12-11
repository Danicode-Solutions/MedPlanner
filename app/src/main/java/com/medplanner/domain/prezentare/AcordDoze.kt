package com.medplanner.domain.prezentare

/**
 * „de" intre numeral si substantiv, dupa regula limbii romane: de la 20 in sus,
 * cand ultimele doua cifre sunt 00 sau 20–99 („20 de doze", „120 de doze",
 * „101 doze", „111 doze").
 */
fun cuDe(numar: Int): Boolean {
    val ultimeleDoua = numar % 100
    return numar >= 20 && (ultimeleDoua == 0 || ultimeleDoua >= 20)
}

/** „1 doză luată", „2 doze luate", „20 de doze luate". */
fun dozeLuate(numar: Int): String = when {
    numar == 1 -> "1 doză luată"
    cuDe(numar) -> "$numar de doze luate"
    else -> "$numar doze luate"
}

/** „1 doză luată din 1", „2 doze luate din 3", „20 de doze luate din 21". */
fun dozeLuateDin(luate: Int, trecute: Int): String = "${dozeLuate(luate)} din $trecute"
