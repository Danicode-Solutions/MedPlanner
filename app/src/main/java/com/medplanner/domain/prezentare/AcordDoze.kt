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

/**
 * Numar + substantiv, acordate: „1 zi", „2 zile", „19 zile", „20 de zile",
 * „101 zile". Singura regula din aplicatie pentru numerale — nu se mai scrie
 * `if (n == 1) ... else ...` pe loc, fiindca uita „de".
 */
fun cuNumar(numar: Int, singular: String, plural: String): String = when {
    numar == 1 -> "1 $singular"
    cuDe(numar) -> "$numar de $plural"
    else -> "$numar $plural"
}

/** „1 doză luată", „2 doze luate", „20 de doze luate". */
fun dozeLuate(numar: Int): String = cuNumar(numar, "doză luată", "doze luate")

/** „1 doză luată din 1", „2 doze luate din 3", „20 de doze luate din 21". */
fun dozeLuateDin(luate: Int, trecute: Int): String = "${dozeLuate(luate)} din $trecute"

/**
 * „1 din 1 doză luată azi", „2 din 4 doze luate azi", „5 din 20 de doze luate azi".
 * Substantivul se acorda cu totalul, cel care urmeaza dupa „din".
 */
fun progresZilei(luate: Int, total: Int): String =
    "$luate din ${cuNumar(total, "doză luată", "doze luate")} azi"
