package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.escaladare.textEscaladare
import org.junit.Test
import java.time.LocalTime

class TextEscaladareTest {

    private fun text(minute: Long?) = textEscaladare(
        numePersoana = "Maria",
        denumire = "Nolpaza",
        oraDoza = LocalTime.of(8, 0),
        minuteDeLaSincronizare = minute,
    )

    @Test
    fun `un telefon proaspat sincronizat da formularea simpla`() {
        assertThat(text(minute = 10L)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `un telefon nesincronizat de ore spune asta primul`() {
        assertThat(text(minute = 180L)).isEqualTo(
            "Telefonul Mariei nu s-a sincronizat de 3 h. " +
                "Nolpaza de la 08:00 este neconfirmată."
        )
    }

    @Test
    fun `o persoana fara telefon propriu da formularea simpla`() {
        // Cazul cel mai frecvent: mama nu are telefon, dozele ei sunt pe telefonul
        // fiului. Nu exista nicio sincronizare de asteptat, deci nu e nimic
        // suspect in absenta ei.
        assertThat(text(minute = null)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `exact la prag se foloseste inca formularea simpla`() {
        assertThat(text(minute = 60L)).isEqualTo("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `imediat peste prag se trece la formularea cu telefonul`() {
        assertThat(text(minute = 61L)).contains("nu s-a sincronizat")
    }

    @Test
    fun `durata se scrie in ore cand trece de o ora, in minute sub`() {
        assertThat(text(minute = 90L)).contains("de 1 h 30 min")
        assertThat(text(minute = 120L)).contains("de 2 h")
    }

    @Test
    fun `o zi intreaga fara sincronizare se scrie in zile`() {
        assertThat(text(minute = 60L * 30L)).contains("de 1 zi")
        assertThat(text(minute = 60L * 24L * 3L)).contains("de 3 zile")
    }

    @Test
    fun `un nume masculin nu primeste genitiv gresit de feminin`() {
        val text = textEscaladare(
            numePersoana = "Ion",
            denumire = "Concor",
            oraDoza = LocalTime.of(20, 0),
            minuteDeLaSincronizare = 200L,
        )

        // „Telefonul Ion" e stangaci, dar de inteles. O lista de exceptii ar
        // gresi altfel, si mai des.
        assertThat(text).contains("Telefonul Ion nu s-a sincronizat")
    }
}
