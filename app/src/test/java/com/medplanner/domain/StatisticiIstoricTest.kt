package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.istoric.DozaInIstoric
import com.medplanner.domain.istoric.IntrareIstoric
import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.istoric.aderentaDin
import com.medplanner.domain.istoric.statisticiDin
import com.medplanner.domain.model.StareDoza
import org.junit.Test
import java.time.Duration
import java.time.Instant

class StatisticiIstoricTest {

    private val acum: Instant = Instant.parse("2026-09-10T12:00:00Z")

    private fun intrare(
        denumire: String,
        cuOreInUrma: Long,
        stare: StareDoza,
        intarziereMinute: Long? = null,
        tratamentId: String = denumire,
    ): IntrareIstoric {
        val programat = acum.minus(Duration.ofHours(cuOreInUrma))
        return IntrareIstoric(
            tratamentId = tratamentId,
            denumire = denumire,
            programatLa = programat,
            confirmatLa = intarziereMinute?.let { programat.plus(Duration.ofMinutes(it)) },
            stare = stare,
        )
    }

    @Test
    fun `aderenta numara luatele din tot ce ar fi trebuit luat`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(3)), StareDoza.LUATA),
            DozaInIstoric(acum.minus(Duration.ofHours(2)), StareDoza.SARITA),
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.LUATA),
        )

        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(2.0 / 3.0)
    }

    @Test
    fun `restanta trecuta intra la numitor, nu se ignora`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(2)), StareDoza.LUATA),
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE),
        )

        // O doza a carei ora a trecut si care n-a fost confirmata e o doza ratata,
        // nu o doza care nu conteaza. Altfel aderenta ar arata 100% pentru cineva
        // care n-a confirmat nimic.
        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(0.5)
    }

    @Test
    fun `dozele viitoare nu intra in aderenta`() {
        val doze = listOf(
            DozaInIstoric(acum.minus(Duration.ofHours(1)), StareDoza.LUATA),
            DozaInIstoric(acum.plus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE),
        )

        assertThat(aderentaDin(doze, acum)).isWithin(0.001).of(1.0)
    }

    @Test
    fun `fara nicio doza trecuta aderenta e necunoscuta, nu zero`() {
        val doze = listOf(DozaInIstoric(acum.plus(Duration.ofHours(1)), StareDoza.IN_ASTEPTARE))

        // Zero la suta arata ca un esec; absenta datelor e altceva.
        assertThat(aderentaDin(doze, acum)).isNull()
    }

    @Test
    fun `intarzierea medie se calculeaza doar peste dozele luate`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA, intarziereMinute = 10),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 30),
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
        )

        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isEqualTo(20L)
    }

    @Test
    fun `o doza luata mai devreme nu scade intarzierea medie`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.LUATA, intarziereMinute = -20),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 40),
        )

        // Media cu semn ar da 10 minute si ar ascunde intarzierea reala de 40.
        // „Mai devreme" nu e o intarziere negativa, e absenta unei intarzieri.
        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isEqualTo(20L)
    }

    @Test
    fun `fara nicio doza luata intarzierea medie e necunoscuta`() {
        val intrari = listOf(intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA))

        assertThat(statisticiDin(intrari, acum).intarziereMedieMinute).isNull()
    }

    @Test
    fun `cel mai ratat medicament e cel cu cele mai multe sarite si restante`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.IN_ASTEPTARE),
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 0),
            intrare("Concor", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 2, StareDoza.LUATA, intarziereMinute = 0),
        )

        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Nolpaza")
    }

    @Test
    fun `o singura ratare nu e un tipar si nu se raporteaza`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 2, StareDoza.LUATA, intarziereMinute = 0),
        )

        // O ratare e un accident. Afisata ca „medicamentul cel mai ratat", ar
        // impinge utilizatorul sa schimbe o ora pe baza de zgomot.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isNull()
    }

    @Test
    fun `la egalitate se alege determinist, alfabetic`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 4, StareDoza.SARITA),
            intrare("Concor", cuOreInUrma = 3, StareDoza.SARITA),
        )

        // Ordinea din baza nu trebuie sa schimbe ce scrie pe ecran de la o
        // reimprospatare la alta.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Concor")
    }

    @Test
    fun `ratarile se numara pe denumire, nu pe tratament`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 6, StareDoza.SARITA, tratamentId = "tr-vechi"),
            intrare("Nolpaza", cuOreInUrma = 5, StareDoza.SARITA, tratamentId = "tr-nou"),
        )

        // Acelasi medicament reintrodus ca tratament nou ramane acelasi medicament
        // pentru cineva care se uita la ecran.
        assertThat(statisticiDin(intrari, acum).celMaiRatat).isEqualTo("Nolpaza")
    }

    @Test
    fun `numaratorile se raporteaza separat, nu doar procentul`() {
        val intrari = listOf(
            intrare("Nolpaza", cuOreInUrma = 4, StareDoza.LUATA, intarziereMinute = 0),
            intrare("Nolpaza", cuOreInUrma = 3, StareDoza.SARITA),
            intrare("Nolpaza", cuOreInUrma = 2, StareDoza.IN_ASTEPTARE),
            intrare("Nolpaza", cuOreInUrma = -2, StareDoza.IN_ASTEPTARE),
        )

        val statistici = statisticiDin(intrari, acum)

        assertThat(statistici.trecute).isEqualTo(3)
        assertThat(statistici.luate).isEqualTo(1)
        assertThat(statistici.sarite).isEqualTo(1)
        assertThat(statistici.restante).isEqualTo(1)
    }

    @Test
    fun `un istoric gol produce statistici goale, nu o exceptie`() {
        assertThat(statisticiDin(emptyList(), acum)).isEqualTo(StatisticiIstoric.GOALA)
    }
}
