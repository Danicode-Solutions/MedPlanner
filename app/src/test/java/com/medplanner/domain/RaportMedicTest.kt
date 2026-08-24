package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.raport.AntetRaport
import com.medplanner.domain.raport.TratamentInRaport
import com.medplanner.domain.raport.construiesteRaport
import com.medplanner.fixturi.ZONA_RO
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class RaportMedicTest {

    private val acum: Instant = Instant.parse("2026-09-10T12:00:00Z")

    private val antet = AntetRaport(
        numePersoana = "Maria Popescu",
        dataNasterii = LocalDate.of(1950, 3, 12),
        medicNume = "Dr. Ionescu",
        de = LocalDate.of(2026, 8, 1),
        panaLa = LocalDate.of(2026, 9, 10),
        generatLa = LocalDate.of(2026, 9, 10),
    )

    private fun intrare(
        denumire: String,
        cuOreInUrma: Long,
        stare: StareDoza,
        tratamentId: String = denumire,
    ): IntrareIstoric {
        val programat = acum.minus(Duration.ofHours(cuOreInUrma))
        return IntrareIstoric(
            tratamentId = tratamentId,
            denumire = denumire,
            programatLa = programat,
            confirmatLa = if (stare == StareDoza.LUATA) programat else null,
            stare = stare,
        )
    }

    /**
     * Trei medicamente distincte, in ordine nici alfabetica, nici cronologica —
     * folosita de testele care verifica exact aceste doua ordonari.
     */
    private val intrari = listOf(
        intrare("Nolpaza", cuOreInUrma = 3, StareDoza.LUATA),
        intrare("Concor", cuOreInUrma = 5, StareDoza.LUATA),
        intrare("Aspenter", cuOreInUrma = 1, StareDoza.LUATA),
    )

    @Test
    fun `statisticile raportului sunt cele ale ecranului de istoric`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 3, StareDoza.LUATA),
        )

        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        // Aceeasi functie, nu o a doua implementare: doua procente diferite —
        // unul pe ecran, altul pe hartia dusa la medic — ar fi mai rau decat
        // niciun raport.
        assertThat(raport.statistici).isEqualTo(statisticiDin(intrari, acum))
    }

    @Test
    fun `aderenta se sparge pe medicament`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 3, StareDoza.LUATA),
        )

        val peMedicament = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)
            .aderentaPeMedicament

        assertThat(peMedicament.single { it.denumire == "Nolpaza" }.procent)
            .isWithin(0.001).of(0.5)
        assertThat(peMedicament.single { it.denumire == "Concor" }.procent)
            .isWithin(0.001).of(1.0)
    }

    @Test
    fun `medicamentele apar in ordine alfabetica`() {
        // Ordinea din baza n-are voie sa schimbe ordinea de pe hartie de la o
        // generare la alta — medicul compara doua rapoarte succesive.
        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        assertThat(raport.aderentaPeMedicament.map { it.denumire })
            .isInOrder()
    }

    @Test
    fun `jurnalul e cronologic, cel mai vechi primul`() {
        // Invers decat pe ecran: hartia se citeste de sus in jos, ca o poveste.
        val jurnal = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO).jurnal

        // Comparator explicit: kotlin.Pair nu implementeaza Comparable, iar
        // isInOrder() fara comparator ar arunca ClassCastException la rulare.
        assertThat(jurnal.map { LocalDateTime.of(it.zi, it.ora) })
            .isInOrder(naturalOrder<LocalDateTime>())
    }

    @Test
    fun `dozele viitoare nu intra in jurnal`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 2, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = -2, StareDoza.IN_ASTEPTARE),
        )

        // Un raport pentru medic descrie ce s-a intamplat, nu ce urmeaza.
        //
        // Se aserteaza CARE intrare a ramas, nu cate. Numarand doar, un filtru
        // inversat — care ar pastra viitorul si ar arunca trecutul — ar da tot
        // una singura, si ar trece verde.
        val jurnal = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO).jurnal

        assertThat(jurnal).hasSize(1)
        assertThat(jurnal.single().stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `numaratoarea per medicament spune cate din cate`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.LUATA),
        )

        val rand = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)
            .aderentaPeMedicament
            .single()

        // Pe hartia dusa la medic, „2 luate din 3" si „0 din 3" sunt doua
        // decizii clinice diferite. Procentul singur nu prinde inversarea
        // celor doua campuri.
        assertThat(rand.luate).isEqualTo(2)
        assertThat(rand.trecute).isEqualTo(3)
    }

    @Test
    fun `tratamentele ajung in raport, in ordine alfabetica`() {
        val tratamente = listOf(
            TratamentInRaport("Nolpaza", "1 pastilă", "zilnic, 08:00"),
            TratamentInRaport("Aspenter", "1 pastilă", "zilnic, 20:00"),
        )

        val raport = construiesteRaport(antet, tratamente, emptyList(), acum, ZONA_RO)

        assertThat(raport.tratamente.map { it.denumire })
            .containsExactly("Aspenter", "Nolpaza")
            .inOrder()
    }

    @Test
    fun `un medicament fara nicio doza trecuta are procent necunoscut, nu zero`() {
        val intrari = listOf(intrare("Nolpaza", cuOreInUrma = -5, StareDoza.IN_ASTEPTARE))

        val raport = construiesteRaport(antet, emptyList(), intrari, acum, ZONA_RO)

        assertThat(raport.aderentaPeMedicament).isEmpty()
    }

    @Test
    fun `un raport gol e valid, nu o exceptie`() {
        val raport = construiesteRaport(antet, emptyList(), emptyList(), acum, ZONA_RO)

        assertThat(raport.jurnal).isEmpty()
        assertThat(raport.statistici).isEqualTo(StatisticiIstoric.GOALA)
    }
}
