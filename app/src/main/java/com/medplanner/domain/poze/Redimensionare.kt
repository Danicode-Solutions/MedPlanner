package com.medplanner.domain.poze

/**
 * Regula din spec, sectiunea 9.3: maximum 1280px pe latura lunga, JPEG 80.
 *
 * Nu e o optimizare. Fara ea, 40 de tratamente inseamna peste 150 MB de arhiva,
 * iar backup-ul — functia care exista ca sa salveze datele — devine cea care le
 * face imposibil de salvat.
 */
const val MAX_LATURA = 1280
const val CALITATE_JPEG = 80

data class Dimensiuni(val latime: Int, val inaltime: Int)

/**
 * Cat de mare devine poza dupa micsorare, cu proportia pastrata.
 *
 * O poza deja mai mica ramane neatinsa: marita, ar fi doar o poza mica si grea.
 */
fun dimensiuniTinta(sursa: Dimensiuni, maxLaturaLunga: Int = MAX_LATURA): Dimensiuni {
    val laturaLunga = maxOf(sursa.latime, sursa.inaltime)
    if (laturaLunga <= maxLaturaLunga) return sursa

    val factor = maxLaturaLunga.toDouble() / laturaLunga

    // `coerceAtLeast(1)`: o poza panoramica extrema ar da zero dupa rotunjire,
    // iar createScaledBitmap arunca pe zero.
    return Dimensiuni(
        latime = (sursa.latime * factor).toInt().coerceAtLeast(1),
        inaltime = (sursa.inaltime * factor).toInt().coerceAtLeast(1),
    )
}

/**
 * `inSampleSize` pentru decodarea economica.
 *
 * BitmapFactory rotunjeste valoarea in jos la o putere a lui doi, deci o
 * calculam la fel — altfel citim in memorie mai mult decat credem. Se opreste
 * INAINTE de a coborî sub tinta: o esantionare prea mare ar da o poza mai mica
 * si mai neclara decat s-a cerut, iar scalarea ulterioara n-o poate repara.
 */
fun esantionare(sursa: Dimensiuni, tinta: Dimensiuni): Int {
    var esantion = 1
    while (
        sursa.latime / (esantion * 2) >= tinta.latime &&
        sursa.inaltime / (esantion * 2) >= tinta.inaltime
    ) {
        esantion *= 2
    }
    return esantion
}
