package com.medplanner.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.poze.StocarePoze
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream

@RunWith(RobolectricTestRunner::class)
class StocarePozeTest {

    private lateinit var stocare: StocarePoze

    @Before
    fun pregateste() {
        stocare = StocarePoze(ApplicationProvider.getApplicationContext<Context>())
    }

    /** JPEG real, generat in memorie, ca decodarea sa aiba ce decoda. */
    private fun jpeg(latime: Int, inaltime: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(latime, inaltime, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            .toByteArray()
    }

    @Test
    fun `salvarea intoarce o cale si scrie un fisier`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())

        assertThat(cale).isNotNull()
        assertThat(stocare.exista(cale!!)).isTrue()
        assertThat(stocare.fisier(cale).length()).isGreaterThan(0L)
    }

    @Test
    fun `doua salvari dau doua fisiere distincte`() = runTest {
        val prima = stocare.salveaza(jpeg(400, 300).inputStream())
        val adoua = stocare.salveaza(jpeg(400, 300).inputStream())

        assertThat(prima).isNotEqualTo(adoua)
        assertThat(stocare.toateCaile()).hasSize(2)
    }

    @Test
    fun `o poza mare se micsoreaza la salvare`() = runTest {
        val cale = stocare.salveaza(jpeg(4000, 3000).inputStream())!!

        val decodata = BitmapFactory.decodeFile(stocare.fisier(cale).path)
        assertThat(maxOf(decodata.width, decodata.height)).isAtMost(1280)
    }

    @Test
    fun `o poza mica ramane la dimensiunea ei`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())!!

        val decodata = BitmapFactory.decodeFile(stocare.fisier(cale).path)
        assertThat(decodata.width).isEqualTo(400)
        assertThat(decodata.height).isEqualTo(300)
    }

    @Test
    fun `un flux care nu se poate citi nu darama nimic`() = runTest {
        // Utilizatorul poate alege orice din selectorul de sistem, iar fluxul
        // primit se poate rupe la mijloc — furnizorul moare, cardul iese.
        //
        // Cazul inrudit — un flux citibil care nu contine o imagine — NU se
        // poate testa aici: ShadowBitmapFactory din Robolectric nu decodeaza cu
        // adevarat, ci intoarce un bitmap indiferent de octetii primiti, deci
        // ramura `decodeByteArray == null` din StocarePoze e inaccesibila pe
        // JVM. Verificarea ei sta in matricea manuala, proba F6.
        val rupt = object : InputStream() {
            override fun read(): Int = throw IOException("flux rupt")
        }

        val cale = stocare.salveaza(rupt)

        assertThat(cale).isNull()
        assertThat(stocare.toateCaile()).isEmpty()
    }

    @Test
    fun `stergerea scoate fisierul`() = runTest {
        val cale = stocare.salveaza(jpeg(400, 300).inputStream())!!

        stocare.sterge(cale)

        assertThat(stocare.exista(cale)).isFalse()
    }

    @Test
    fun `stergerea unui fisier inexistent nu arunca`() = runTest {
        stocare.sterge("photos/nu-exista.jpg")
    }

    @Test
    fun `o cale care iese din folder ramane inauntru`() = runTest {
        // Calea vine din baza, care vine din sincronizare, care vine de pe alt
        // telefon. Nu e input de incredere.
        //
        // Se aserteaza UNDE ajunge calea, nu ca fisierul lipseste: `exista`
        // fals ar fi trecut si daca sanitizarea ar fi fost stearsa, fiindca
        // `/etc/passwd` oricum nu exista in sandbox.
        val tinta = stocare.fisier("../../../etc/passwd")

        assertThat(tinta.parentFile).isEqualTo(stocare.folder)
        assertThat(tinta.name).isEqualTo("passwd")
    }

    @Test
    fun `o cale absoluta ramane inauntru`() = runTest {
        val tinta = stocare.fisier("/data/data/com.medplanner/databases/medplanner.db")

        assertThat(tinta.parentFile).isEqualTo(stocare.folder)
    }

    @Test
    fun `punct-punct nu desemneaza folderul insusi`() = runTest {
        // `File("..").name` e „..", care supravietuieste taierii si arata catre
        // directorul parinte. Fara garda, exista("..") ar raspunde adevarat.
        assertThat(stocare.exista("..")).isFalse()
        assertThat(stocare.exista(".")).isFalse()
    }
}
