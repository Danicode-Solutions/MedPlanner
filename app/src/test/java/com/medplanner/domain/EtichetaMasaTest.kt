package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.prezentare.etichetaRelatieMasa
import org.junit.Test

class EtichetaMasaTest {

    @Test
    fun `etichetele au majuscula si diacritice`() {
        assertThat(etichetaRelatieMasa(RelatieMasa.INAINTE_MASA)).isEqualTo("Înainte de masă")
        assertThat(etichetaRelatieMasa(RelatieMasa.IN_TIMPUL_MESEI)).isEqualTo("În timpul mesei")
        assertThat(etichetaRelatieMasa(RelatieMasa.DUPA_MASA)).isEqualTo("După masă")
        assertThat(etichetaRelatieMasa(RelatieMasa.PE_STOMACUL_GOL)).isEqualTo("Pe stomacul gol")
        assertThat(etichetaRelatieMasa(RelatieMasa.INDIFERENT)).isEqualTo("Indiferent")
    }

    @Test
    fun `nicio eticheta nu ramane fara diacritice acolo unde le cere limba`() {
        // Toate valorile enumului au eticheta, si niciuna nu contine forma veche.
        RelatieMasa.entries.forEach {
            val eticheta = etichetaRelatieMasa(it)
            assertThat(eticheta).isNotEmpty()
            assertThat(eticheta).doesNotContain("Inainte")
            assertThat(eticheta).doesNotContain("Dupa")
            assertThat(eticheta).doesNotContain("In timpul")
        }
    }
}
