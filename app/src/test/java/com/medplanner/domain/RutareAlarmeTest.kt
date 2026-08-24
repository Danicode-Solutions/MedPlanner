package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.rutare.armezPentru
import org.junit.Test

class RutareAlarmeTest {

    @Test
    fun `un singur telefon in gospodarie armeaza pentru toata lumea`() {
        // Cazul cel mai frecvent: fiul are telefonul, mama nu are. Toate
        // persoanele sunt ale acestui dispozitiv, cu sau fara proprietar setat.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 1)).isTrue()
        assertThat(armezPentru(proprietar = "altcineva", eu = "a", numarDispozitive = 1)).isTrue()
    }

    @Test
    fun `cu doua telefoane, fiecare armeaza pentru persoanele lui`() {
        assertThat(armezPentru(proprietar = "a", eu = "a", numarDispozitive = 2)).isTrue()
        assertThat(armezPentru(proprietar = "b", eu = "a", numarDispozitive = 2)).isFalse()
    }

    @Test
    fun `o persoana fara proprietar e a tuturor dispozitivelor`() {
        // Fail-safe spre a suna. Doua alarme pentru aceeasi doza sunt o supararare;
        // zero alarme sunt o pastila neluata.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 2)).isTrue()
        assertThat(armezPentru(proprietar = null, eu = "b", numarDispozitive = 2)).isTrue()
    }

    @Test
    fun `o gospodarie fara niciun dispozitiv inregistrat tot armeaza`() {
        // Se intampla inainte de prima rulare a inrolarii, in faza 3C. Un telefon
        // care nu si-a scris inca randul propriu nu are voie sa taca.
        assertThat(armezPentru(proprietar = null, eu = "a", numarDispozitive = 0)).isTrue()
        assertThat(armezPentru(proprietar = "b", eu = "a", numarDispozitive = 0)).isTrue()
    }

    @Test
    fun `un proprietar sters din gospodarie nu lasa doza fara alarma`() {
        // „c" nu mai exista ca dispozitiv, dar persoana il mai indica. Regula
        // stricta face doza sa nu mai sune pe nimic.
        // NOTA: cazul asta NU e acoperit de functie — ea nu stie ce dispozitive
        // exista. Curatarea lui `dispozitivProprietarId` la stergerea unui
        // dispozitiv e treaba fazei 3C, si e consemnata acolo.
        assertThat(armezPentru(proprietar = "c", eu = "a", numarDispozitive = 2)).isFalse()
    }
}
