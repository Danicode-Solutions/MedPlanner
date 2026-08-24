package com.medplanner.domain.rutare

/**
 * Armez alarma pentru persoana asta?
 *
 * Regula din spec, sectiunea 15.7: fiecare dispozitiv armeaza numai pentru
 * persoanele al caror proprietar e el; o gospodarie cu un singur dispozitiv
 * armeaza pentru toate persoanele.
 *
 * Cele doua cazuri de siguranta — gospodarie cu cel mult un dispozitiv, si
 * persoana fara proprietar — inclina deliberat spre A SUNA. Doua alarme pentru
 * aceeasi doza sunt o supararare pe care si-o rezolva doi oameni intr-o
 * conversatie; zero alarme sunt o pastila neluata, despre care nimeni nu afla.
 */
fun armezPentru(proprietar: String?, eu: String, numarDispozitive: Int): Boolean = when {
    numarDispozitive <= 1 -> true
    proprietar == null -> true
    else -> proprietar == eu
}
