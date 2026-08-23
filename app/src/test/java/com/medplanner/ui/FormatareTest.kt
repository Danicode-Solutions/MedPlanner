package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.comun.dataInCuvinte
import com.medplanner.ui.comun.durataPanaLa
import com.medplanner.ui.comun.oraScurta
import com.medplanner.ui.comun.ziRelativa
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

/**
 * Pur `java.time`, fara nimic din android.jar — deci nu are nevoie de
 * Robolectric si nu cade in capcana `isReturnDefaultValues`.
 */
class FormatareTest {

    private val azi = LocalDate.of(2026, 9, 1) // marti

    @Test
    fun `ora are mereu doua cifre`() {
        assertThat(oraScurta(LocalTime.of(8, 0))).isEqualTo("08:00")
        assertThat(oraScurta(LocalTime.of(14, 30))).isEqualTo("14:30")
    }

    @Test
    fun `ziua curenta se numeste Azi`() {
        assertThat(ziRelativa(azi, azi)).isEqualTo("Azi")
    }

    @Test
    fun `ziua precedenta se numeste Ieri`() {
        assertThat(ziRelativa(azi.minusDays(1), azi)).isEqualTo("Ieri")
    }

    @Test
    fun `ziua urmatoare se numeste Maine`() {
        assertThat(ziRelativa(azi.plusDays(1), azi)).isEqualTo("Mâine")
    }

    @Test
    fun `o zi mai indepartata se scrie cu ziua saptamanii si luna`() {
        // 28 august 2026 e vineri.
        assertThat(ziRelativa(LocalDate.of(2026, 8, 28), azi)).isEqualTo("vineri, 28 august")
    }

    @Test
    fun `durata sub o ora se exprima in minute`() {
        assertThat(durataPanaLa(20)).isEqualTo("peste 20 min")
    }

    @Test
    fun `durata rotunda se exprima doar in ore`() {
        assertThat(durataPanaLa(120)).isEqualTo("peste 2 h")
    }

    @Test
    fun `durata mixta are si ore si minute`() {
        assertThat(durataPanaLa(90)).isEqualTo("peste 1 h 30 min")
    }

    @Test
    fun `data se scrie in cuvinte, nu ISO`() {
        // „23 august 2026", nu „2026-08-23": data nasterii bunicii nu se citeste
        // in format de baza de date.
        assertThat(dataInCuvinte(LocalDate.of(2026, 8, 23))).isEqualTo("23 august 2026")
    }

    @Test
    fun `o durata trecuta se numeste acum`() {
        assertThat(durataPanaLa(0)).isEqualTo("acum")
        assertThat(durataPanaLa(-15)).isEqualTo("acum")
    }
}
