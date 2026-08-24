package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.poze.Dimensiuni
import com.medplanner.domain.poze.dimensiuniTinta
import com.medplanner.domain.poze.esantionare
import org.junit.Test

class RedimensionareTest {

    @Test
    fun `o poza mai mica decat limita ramane neatinsa`() {
        val sursa = Dimensiuni(800, 600)

        // Nu marim niciodata: o poza mica marita e doar o poza mica, mai grea.
        assertThat(dimensiuniTinta(sursa, maxLaturaLunga = 1280)).isEqualTo(sursa)
    }

    @Test
    fun `o poza lata se micsoreaza pe latime, cu proportia pastrata`() {
        val tinta = dimensiuniTinta(Dimensiuni(4000, 3000), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(1280)
        assertThat(tinta.inaltime).isEqualTo(960)
    }

    @Test
    fun `o poza inalta se micsoreaza pe inaltime`() {
        // Poza facuta cu telefonul tinut vertical — cazul obisnuit.
        val tinta = dimensiuniTinta(Dimensiuni(3000, 4000), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(960)
        assertThat(tinta.inaltime).isEqualTo(1280)
    }

    @Test
    fun `o poza patrata ramane patrata`() {
        assertThat(dimensiuniTinta(Dimensiuni(2000, 2000), maxLaturaLunga = 1280))
            .isEqualTo(Dimensiuni(1280, 1280))
    }

    @Test
    fun `latura scurta nu ajunge niciodata zero`() {
        // Raportul trebuie sa fie destul de extrem incat garda sa se declanseze
        // cu adevarat: la 8000x100 inaltimea iese 16, iar `coerceAtLeast(1)` s-ar
        // putea sterge fara ca testul sa observe.
        //
        // 130000x100 duce inaltimea la 100 × 1280/130000 = 0,98 — adica 0 dupa
        // trunchiere, exact valoarea de la care `createScaledBitmap` arunca.
        val tinta = dimensiuniTinta(Dimensiuni(130_000, 100), maxLaturaLunga = 1280)

        assertThat(tinta.latime).isEqualTo(1280)
        assertThat(tinta.inaltime).isEqualTo(1)
    }

    @Test
    fun `esantionarea e o putere a lui doi`() {
        // BitmapFactory rotunjeste inSampleSize in jos la o putere a lui doi;
        // daca o calculam noi altfel, obtinem alta dimensiune decat cea ceruta.
        listOf(1, 2, 4, 8).forEach { asteptat ->
            val sursa = Dimensiuni(1280 * asteptat, 960 * asteptat)
            assertThat(esantionare(sursa, Dimensiuni(1280, 960))).isEqualTo(asteptat)
        }
    }

    @Test
    fun `esantionarea nu coboara sub unu`() {
        // Sursa deja mai mica decat tinta: nu are sens sa esantionam.
        assertThat(esantionare(Dimensiuni(400, 300), Dimensiuni(1280, 960))).isEqualTo(1)
    }

    @Test
    fun `esantionarea nu sare peste tinta`() {
        // 3000/1280 = 2.34. Esantionarea cu 4 ar da 750px — sub tinta, deci
        // poza ar iesi mai mica si mai neclara decat s-a cerut.
        assertThat(esantionare(Dimensiuni(3000, 2250), Dimensiuni(1280, 960))).isEqualTo(2)
    }
}
