package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.dataTerminare
import org.junit.Test
import java.time.LocalDate

class TerminareTest {

    private val start = LocalDate.of(2026, 9, 1)

    @Test
    fun `fara termen nu are data de terminare`() {
        assertThat(Terminare.FaraTermen.dataTerminare(start)).isNull()
    }

    @Test
    fun `la data returneaza exact data configurata`() {
        val terminare = Terminare.LaData(LocalDate.of(2026, 9, 10))
        assertThat(terminare.dataTerminare(start)).isEqualTo(LocalDate.of(2026, 9, 10))
    }

    @Test
    fun `sapte zile inseamna inclusiv ziua de start`() {
        assertThat(Terminare.DupaNZile(7).dataTerminare(start))
            .isEqualTo(LocalDate.of(2026, 9, 7))
    }

    @Test
    fun `o zi inseamna doar ziua de start`() {
        assertThat(Terminare.DupaNZile(1).dataTerminare(start)).isEqualTo(start)
    }
}
