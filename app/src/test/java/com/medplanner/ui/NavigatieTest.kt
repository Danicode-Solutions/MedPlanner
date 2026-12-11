package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NavigatieTest {

    @Test
    fun `bara de jos are patru destinatii, in ordinea de folosire`() {
        assertThat(Destinatie.entries.map { it.ruta })
            .containsExactly("azi", "istoric", "persoane", "setari")
            .inOrder()
    }

    @Test
    fun `fiecare destinatie are eticheta si pictograma`() {
        Destinatie.entries.forEach {
            assertThat(it.pictograma().name).isNotEmpty()
            assertThat(it.eticheta).isNotEqualTo(0)
        }
    }

    @Test
    fun `ruta cu persoana e distincta de fila din bara`() {
        // O singura ruta cu argument optional n-ar merge: bara de jos ar naviga
        // catre tiparul brut, cu „{persoanaId}" luat drept valoare.
        assertThat(Rute.istoricPersoana("pers-1")).isEqualTo("istoric/pers-1")
        assertThat(Rute.ISTORIC_PERSOANA).isNotEqualTo(Destinatie.ISTORIC.ruta)
    }
}
