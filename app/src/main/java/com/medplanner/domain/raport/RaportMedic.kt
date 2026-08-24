package com.medplanner.domain.raport

import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.istoric.aderentaDin
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.StareDoza
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Antetul hartiei: cine e pacientul, pentru ce perioada, cand s-a generat. */
data class AntetRaport(
    val numePersoana: String,
    val dataNasterii: LocalDate?,
    val medicNume: String?,
    val de: LocalDate,
    val panaLa: LocalDate,
    val generatLa: LocalDate,
)

/** Un tratament asa cum apare in tabelul de sus al raportului. */
data class TratamentInRaport(
    val denumire: String,
    val doza: String,
    val descriere: String,
)

/**
 * Aderenta unui singur medicament, pe perioada raportului.
 *
 * `procent` vine direct din `aderentaDin` — niciodata recalculat aici.
 */
data class AderentaMedicament(
    val denumire: String,
    val luate: Int,
    val trecute: Int,
    val procent: Double?,
)

/** O linie din jurnalul cronologic, in ora locala a raportului. */
data class IntrareRaport(
    val zi: LocalDate,
    val ora: LocalTime,
    val denumire: String,
    val stare: StareDoza,
    val confirmatLaOra: LocalTime?,
)

data class RaportMedic(
    val antet: AntetRaport,
    val tratamente: List<TratamentInRaport>,
    val statistici: StatisticiIstoric,
    val aderentaPeMedicament: List<AderentaMedicament>,
    val jurnal: List<IntrareRaport>,
)

/**
 * Construieste continutul raportului dus la medic.
 *
 * Nu are voie sa aiba propria implementare a aderentei: cifrele globale vin din
 * `statisticiDin`, cele pe medicament din `aderentaDin` aplicat pe grupul
 * fiecarei denumiri. Doua procente diferite — unul pe ecranul de Istoric, altul
 * pe hartia asta — ar fi mai rau decat niciun raport.
 *
 * Ordinea e parte din contract: medicamentele alfabetic (medicul compara doua
 * rapoarte succesive), jurnalul cronologic crescator (hartia se citeste de sus
 * in jos).
 */
fun construiesteRaport(
    antet: AntetRaport,
    tratamente: List<TratamentInRaport>,
    intrari: List<IntrareIstoric>,
    acum: Instant,
    zona: ZoneId,
): RaportMedic {
    val trecute = intrari.filter { !it.programatLa.isAfter(acum) }

    // Cronologic crescator: hartia se citeste ca o poveste, de sus in jos —
    // invers decat lista de pe ecran, care arata cele mai recente primele.
    val jurnal = trecute
        .sortedBy { it.programatLa }
        .map { intrare ->
            val zonat = intrare.programatLa.atZone(zona)
            IntrareRaport(
                zi = zonat.toLocalDate(),
                ora = zonat.toLocalTime(),
                denumire = intrare.denumire,
                stare = intrare.stare,
                confirmatLaOra = intrare.confirmatLa?.atZone(zona)?.toLocalTime(),
            )
        }

    // `toSortedMap()` da ordinea alfabetica gratis, determinist indiferent de
    // ordinea din baza. Un medicament fara nicio doza trecuta (aderentaDin
    // intoarce null) nu are ce cauta in tabel — procentul necunoscut nu e zero.
    val aderentaPeMedicament = intrari
        .groupBy { it.denumire }
        .toSortedMap()
        .mapNotNull { (denumire, grup) ->
            val procent = aderentaDin(grup.map { it.caDoza }, acum) ?: return@mapNotNull null
            val trecutGrup = grup.filter { !it.programatLa.isAfter(acum) }
            AderentaMedicament(
                denumire = denumire,
                luate = trecutGrup.count { it.stare == StareDoza.LUATA },
                trecute = trecutGrup.size,
                procent = procent,
            )
        }

    return RaportMedic(
        antet = antet,
        tratamente = tratamente.sortedBy { it.denumire },
        statistici = statisticiDin(intrari, acum),
        aderentaPeMedicament = aderentaPeMedicament,
        jurnal = jurnal,
    )
}
