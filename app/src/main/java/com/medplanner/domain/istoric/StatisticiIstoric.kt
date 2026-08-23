package com.medplanner.domain.istoric

import com.medplanner.domain.model.StareDoza
import java.time.Duration
import java.time.Instant

/** Minimul de care are nevoie calculul de aderenta despre o doza. */
data class DozaInIstoric(
    val programatLa: Instant,
    val stare: StareDoza,
)

/** O doza asa cum apare in istoric, cu medicamentul de care apartine. */
data class IntrareIstoric(
    val tratamentId: String,
    val denumire: String,
    val programatLa: Instant,
    val confirmatLa: Instant?,
    val stare: StareDoza,
) {
    val caDoza: DozaInIstoric get() = DozaInIstoric(programatLa, stare)
}

data class StatisticiIstoric(
    val trecute: Int,
    val luate: Int,
    val sarite: Int,
    val restante: Int,
    /** `null` cand nu exista nicio doza trecuta — zero la suta ar arata ca un esec. */
    val aderenta: Double?,
    val intarziereMedieMinute: Long?,
    val celMaiRatat: String?,
) {
    companion object {
        val GOALA = StatisticiIstoric(
            trecute = 0,
            luate = 0,
            sarite = 0,
            restante = 0,
            aderenta = null,
            intarziereMedieMinute = null,
            celMaiRatat = null,
        )
    }
}

/**
 * Luate raportat la tot ce ar fi trebuit luat: confirmate, sarite si restante
 * trecute. Dozele viitoare nu intra — inca nu au fost ratate.
 */
fun aderentaDin(doze: List<DozaInIstoric>, acum: Instant): Double? {
    val trecute = doze.filter { !it.programatLa.isAfter(acum) }
    if (trecute.isEmpty()) return null
    return trecute.count { it.stare == StareDoza.LUATA }.toDouble() / trecute.size
}

/**
 * Sub acest prag, „medicamentul cel mai ratat" nu se raporteaza. O ratare e un
 * accident; afisata ca tipar, ar impinge utilizatorul sa schimbe o ora pe baza
 * de zgomot.
 */
private const val PRAG_TIPAR_RATARE = 2

fun statisticiDin(intrari: List<IntrareIstoric>, acum: Instant): StatisticiIstoric {
    if (intrari.isEmpty()) return StatisticiIstoric.GOALA

    val trecute = intrari.filter { !it.programatLa.isAfter(acum) }

    val luate = trecute.filter { it.stare == StareDoza.LUATA }
    val sarite = trecute.filter { it.stare == StareDoza.SARITA }
    val restante = trecute.filter { it.stare == StareDoza.IN_ASTEPTARE }

    // Intarzierile se taie la zero inainte de medie. O doza luata mai devreme
    // nu e o intarziere negativa care sa compenseze una reala; e absenta unei
    // intarzieri. Media cu semn ar ascunde exact ce ne intereseaza.
    val intarzieri = luate.mapNotNull { intrare ->
        intrare.confirmatLa?.let {
            Duration.between(intrare.programatLa, it).toMinutes().coerceAtLeast(0L)
        }
    }

    val ratariPeDenumire = (sarite + restante)
        .groupingBy { it.denumire }
        .eachCount()

    // Sortarea dupa denumire inainte de maxByOrNull face alegerea determinista
    // la egalitate: ordinea din baza nu trebuie sa schimbe ce scrie pe ecran.
    val celMaiRatat = ratariPeDenumire.entries
        .sortedBy { it.key }
        .maxByOrNull { it.value }
        ?.takeIf { it.value >= PRAG_TIPAR_RATARE }
        ?.key

    return StatisticiIstoric(
        trecute = trecute.size,
        luate = luate.size,
        sarite = sarite.size,
        restante = restante.size,
        aderenta = aderentaDin(intrari.map { it.caDoza }, acum),
        intarziereMedieMinute = if (intarzieri.isEmpty()) null else intarzieri.average().toLong(),
        celMaiRatat = celMaiRatat,
    )
}
