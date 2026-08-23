package com.medplanner.ui

import com.google.common.truth.Truth.assertThat
import com.medplanner.ui.configurare.GhidAutostart
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Robolectric e obligatoriu aici, desi testul pare pur.
 *
 * `testOptions.unitTests.isReturnDefaultValues = true` face ca apelurile catre
 * android.jar sa returneze valori implicite in loc sa arunce. Fara Robolectric,
 * `Intent().setComponent(...)` returneaza null tacut, iar testul esueaza cu un
 * mesaj care nu spune de ce.
 */
@RunWith(RobolectricTestRunner::class)
class GhidAutostartTest {

    @Test
    fun `xiaomi are un intent dedicat`() {
        val intent = GhidAutostart.intentPentru("Xiaomi")
        assertThat(intent?.component?.packageName).isEqualTo("com.miui.securitycenter")
    }

    @Test
    fun `numele producatorului se compara fara sa conteze majusculele`() {
        assertThat(GhidAutostart.intentPentru("xiaomi")).isNotNull()
        assertThat(GhidAutostart.intentPentru("XIAOMI")).isNotNull()
    }

    @Test
    fun `toti producatorii cunoscuti au intent`() {
        listOf("Xiaomi", "Redmi", "POCO", "HUAWEI", "HONOR", "OPPO", "vivo", "realme", "samsung")
            .forEach { assertThat(GhidAutostart.intentPentru(it)).isNotNull() }
    }

    @Test
    fun `un producator necunoscut nu are intent dedicat`() {
        assertThat(GhidAutostart.intentPentru("Nokia")).isNull()
    }

    @Test
    fun `fiecare producator cunoscut are si instructiuni scrise`() {
        listOf("Xiaomi", "HUAWEI", "OPPO", "vivo", "samsung").forEach {
            assertThat(GhidAutostart.instructiuni(it)).isNotEqualTo(0)
        }
    }

    @Test
    fun `un producator necunoscut primeste instructiuni generice`() {
        assertThat(GhidAutostart.instructiuni("Nokia"))
            .isEqualTo(com.medplanner.R.string.autostart_generic)
    }
}
