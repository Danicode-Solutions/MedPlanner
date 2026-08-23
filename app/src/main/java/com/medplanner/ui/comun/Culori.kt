package com.medplanner.ui.comun

/**
 * Paleta pentru pastilele persoanelor.
 *
 * Opt culori alese sa ramana distincte si la deuteranopie si la protanopie —
 * nu doar „opt culori diferite". Chiar si asa, culoarea nu e niciodata singurul
 * purtator de informatie: pastila poarta si initiala.
 */
object Culori {
    val PALETA: List<Int> = listOf(
        0xFF1B6CA8.toInt(), // albastru
        0xFFD1495B.toInt(), // rosu
        0xFF00798C.toInt(), // teal
        0xFFEDAE49.toInt(), // galben-portocaliu
        0xFF6A4C93.toInt(), // violet
        0xFF3B7A57.toInt(), // verde inchis
        0xFF8D6346.toInt(), // maro
        0xFF4A4E69.toInt(), // gri-albastrui
    )

    /** Prima culoare nefolosita, ca doua persoane sa nu primeasca acelasi cerc. */
    fun urmatoarea(folosite: List<Int>): Int =
        PALETA.firstOrNull { it !in folosite } ?: PALETA[folosite.size % PALETA.size]
}
