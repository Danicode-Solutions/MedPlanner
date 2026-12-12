package com.medplanner.alarm

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Robolectric nu arunca `SecurityException` cand lipseste permisiunea de alarme
 * exacte, deci coborarea pe trepte se verifica aici, cu apeluri care arunca la
 * comanda, exact cum face Android 12+.
 */
class ArmareAlarmaTest {

    private val apeluri = mutableListOf<String>()

    private fun apel(nume: String, arunca: Boolean = false): () -> Unit = {
        apeluri += nume
        if (arunca) throw SecurityException("lipseste permisiunea de alarme exacte")
    }

    @Test
    fun `cu permisiune se foloseste alarma de ceas si nimic altceva`() {
        val fel = armeazaCatDeBine(true, apel("ceas"), apel("exacta"), apel("inexacta"))

        assertThat(fel).isEqualTo(FelArmare.CEAS)
        assertThat(apeluri).containsExactly("ceas")
    }

    @Test
    fun `fara permisiune, dar scutita de optimizarea bateriei, ramane exacta`() {
        val fel = armeazaCatDeBine(false, apel("ceas"), apel("exacta"), apel("inexacta"))

        assertThat(fel).isEqualTo(FelArmare.EXACTA)
        assertThat(apeluri).containsExactly("exacta")
    }

    @Test
    fun `fara permisiune si fara scutire, coboara la inexacta in loc sa arunce`() {
        val fel = armeazaCatDeBine(false, apel("ceas"), apel("exacta", arunca = true), apel("inexacta"))

        assertThat(fel).isEqualTo(FelArmare.INEXACTA)
        assertThat(apeluri).containsExactly("exacta", "inexacta").inOrder()
    }

    @Test
    fun `permisiunea revocata intre verificare si apel nu opreste armarea`() {
        val fel = armeazaCatDeBine(
            true,
            apel("ceas", arunca = true),
            apel("exacta", arunca = true),
            apel("inexacta"),
        )

        assertThat(fel).isEqualTo(FelArmare.INEXACTA)
        assertThat(apeluri).containsExactly("ceas", "exacta", "inexacta").inOrder()
    }
}
