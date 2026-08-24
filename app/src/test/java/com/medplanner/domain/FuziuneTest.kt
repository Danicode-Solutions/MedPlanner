package com.medplanner.domain

import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.sincronizare.DozaSincronizabila
import com.medplanner.domain.sincronizare.RandSincronizabil
import com.medplanner.domain.sincronizare.castigator
import com.medplanner.domain.sincronizare.castigatorDoza
import org.junit.Test

class FuziuneTest {

    private data class Rand(
        override val id: String = "r1",
        override val modificatLa: Long,
        override val dispozitivOrigine: String,
    ) : RandSincronizabil

    private data class RandDoza(
        override val id: String = "d1",
        override val modificatLa: Long,
        override val dispozitivOrigine: String = "a",
        override val stare: StareDoza,
        override val confirmatLa: Long? = null,
    ) : DozaSincronizabila

    // ---- regula generala ----

    @Test
    fun `randul mai nou castiga`() {
        val vechi = Rand(modificatLa = 100, dispozitivOrigine = "a")
        val nou = Rand(modificatLa = 200, dispozitivOrigine = "b")

        assertThat(castigator(local = vechi, remote = nou)).isEqualTo(nou)
        assertThat(castigator(local = nou, remote = vechi)).isEqualTo(nou)
    }

    @Test
    fun `un rand care lipseste local se preia`() {
        val remote = Rand(modificatLa = 100, dispozitivOrigine = "b")

        assertThat(castigator(local = null, remote = remote)).isEqualTo(remote)
    }

    @Test
    fun `un rand care lipseste remote se pastreaza`() {
        val local = Rand(modificatLa = 100, dispozitivOrigine = "a")

        assertThat(castigator(local = local, remote = null)).isEqualTo(local)
    }

    @Test
    fun `la marcaj de timp egal castiga dispozitivul mai mic lexicografic`() {
        val a = Rand(modificatLa = 100, dispozitivOrigine = "aaa")
        val b = Rand(modificatLa = 100, dispozitivOrigine = "bbb")

        // Arbitrar, dar determinist: ambele telefoane trebuie sa aleaga la fel,
        // altfel se cearta la nesfarsit, fiecare retrimitand versiunea lui.
        assertThat(castigator(local = a, remote = b)).isEqualTo(a)
        assertThat(castigator(local = b, remote = a)).isEqualTo(a)
    }

    @Test
    fun `fuziunea e comutativa pentru orice pereche`() {
        val exemple = listOf(
            Rand(modificatLa = 1, dispozitivOrigine = "a"),
            Rand(modificatLa = 1, dispozitivOrigine = "b"),
            Rand(modificatLa = 2, dispozitivOrigine = "a"),
            Rand(modificatLa = 2, dispozitivOrigine = "b"),
        )

        // Proprietatea de care depinde convergenta: rezultatul nu depinde de care
        // telefon face fuziunea.
        exemple.forEach { x ->
            exemple.forEach { y ->
                assertThat(castigator(x, y)).isEqualTo(castigator(y, x))
            }
        }
    }

    @Test
    fun `doua randuri nule dau null`() {
        assertThat(castigator<Rand>(local = null, remote = null)).isNull()
    }

    // ---- exceptia dozei ----

    @Test
    fun `o confirmare bate o stare in asteptare mai noua`() {
        val luata = RandDoza(modificatLa = 805, stare = StareDoza.LUATA, confirmatLa = 805)
        val inAsteptare = RandDoza(modificatLa = 807, stare = StareDoza.IN_ASTEPTARE)

        // Pastila a fost inghitita. Un ceas nesincronizat nu sterge un fapt din
        // lumea reala — si nici nu suna din nou pentru o doza deja luata.
        assertThat(castigatorDoza(local = inAsteptare, remote = luata)).isEqualTo(luata)
        assertThat(castigatorDoza(local = luata, remote = inAsteptare)).isEqualTo(luata)
    }

    @Test
    fun `o sarire bate o stare in asteptare mai noua`() {
        val sarita = RandDoza(modificatLa = 100, stare = StareDoza.SARITA)
        val inAsteptare = RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE)

        assertThat(castigatorDoza(local = inAsteptare, remote = sarita)).isEqualTo(sarita)
    }

    @Test
    fun `o confirmare bate o sarire mai noua`() {
        val luata = RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 100)
        val sarita = RandDoza(modificatLa = 200, stare = StareDoza.SARITA)

        // Precedenta din spec: LUATA > SARITA > IN_ASTEPTARE.
        assertThat(castigatorDoza(local = sarita, remote = luata)).isEqualTo(luata)
    }

    @Test
    fun `intre doua confirmari castiga cea mai devreme`() {
        val devreme = RandDoza(
            modificatLa = 500,
            dispozitivOrigine = "b",
            stare = StareDoza.LUATA,
            confirmatLa = 100,
        )
        val tarziu = RandDoza(
            modificatLa = 200,
            dispozitivOrigine = "a",
            stare = StareDoza.LUATA,
            confirmatLa = 300,
        )

        // Momentul luarii e faptul; momentul scrierii in baza e doar contabilitate.
        assertThat(castigatorDoza(local = tarziu, remote = devreme)).isEqualTo(devreme)
        assertThat(castigatorDoza(local = devreme, remote = tarziu)).isEqualTo(devreme)
    }

    @Test
    fun `la aceeasi stare fara confirmare se aplica regula generala`() {
        val vechi = RandDoza(modificatLa = 100, stare = StareDoza.IN_ASTEPTARE)
        val nou = RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE)

        assertThat(castigatorDoza(local = vechi, remote = nou)).isEqualTo(nou)
    }

    @Test
    fun `fuziunea dozelor e comutativa pentru orice pereche`() {
        val exemple = listOf(
            RandDoza(modificatLa = 100, stare = StareDoza.IN_ASTEPTARE),
            RandDoza(modificatLa = 200, stare = StareDoza.IN_ASTEPTARE, dispozitivOrigine = "b"),
            RandDoza(modificatLa = 100, stare = StareDoza.SARITA),
            RandDoza(modificatLa = 300, stare = StareDoza.SARITA, dispozitivOrigine = "b"),
            RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 50),
            RandDoza(modificatLa = 400, stare = StareDoza.LUATA, confirmatLa = 90, dispozitivOrigine = "b"),
        )

        exemple.forEach { x ->
            exemple.forEach { y ->
                assertThat(castigatorDoza(x, y)).isEqualTo(castigatorDoza(y, x))
            }
        }
    }

    @Test
    fun `o doza care lipseste de o parte se preia de cealalta`() {
        val doza = RandDoza(modificatLa = 100, stare = StareDoza.LUATA, confirmatLa = 100)

        assertThat(castigatorDoza(local = null, remote = doza)).isEqualTo(doza)
        assertThat(castigatorDoza(local = doza, remote = null)).isEqualTo(doza)
    }
}
