package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.File

/**
 * Pachetul `domain` trebuie sa ramana Kotlin pur, fara nicio dependenta de Android.
 * Asta face ca regulile de dozare sa fie testabile pe JVM, fara emulator,
 * si pastreaza deschisa optiunea unui port pe alta platforma.
 */
class PuritateDomeniuTest {

    private val radacina = File("src/main/java/com/medplanner/domain")

    @Test
    fun `niciun fisier din domain nu importa Android`() {
        assertThat(radacina.isDirectory).isTrue()

        val vinovate = radacina.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { fisier ->
                fisier.readLines().any { linie ->
                    val curat = linie.trim()
                    curat.startsWith("import android.") || curat.startsWith("import androidx.")
                }
            }
            .map { it.path }
            .toList()

        assertThat(vinovate).isEmpty()
    }

    @Test
    fun `domeniul contine efectiv fisiere de verificat`() {
        val numar = radacina.walkTopDown().count { it.isFile && it.extension == "kt" }
        assertThat(numar).isAtLeast(5)
    }
}
