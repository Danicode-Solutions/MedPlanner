package com.medplanner.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.poze.CuratatorPoze
import com.medplanner.data.poze.StocarePoze
import com.medplanner.fixturi.tratamentEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
class CuratatorPozeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var poze: StocarePoze
    private lateinit var curatator: CuratatorPoze

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        poze = StocarePoze(context)
        curatator = CuratatorPoze(db.tratamentDao(), poze)
    }

    @After
    fun inchide() = db.close()

    /** JPEG real, generat in memorie, ca decodarea sa aiba ce decoda. */
    private fun jpeg(latime: Int, inaltime: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(latime, inaltime, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            .toByteArray()
    }

    @Test
    fun `o poza referita de un tratament ramane`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        db.tratamentDao().insereaza(tratamentEntity(id = "tr-1", pozaCale = cale))

        curatator.curata()

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `o poza pe care n-o refera nimeni se sterge`() = runTest {
        val orfana = poze.salveaza(jpeg(400, 300).inputStream())!!

        assertThat(curatator.curata()).isEqualTo(1)
        assertThat(poze.exista(orfana)).isFalse()
    }

    @Test
    fun `o poza referita de un tratament sters LOGIC ramane`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        db.tratamentDao().insereaza(tratamentEntity(id = "tr-1", pozaCale = cale, sters = true))

        // Stergerea logica se poate anula printr-o editare de pe celalalt telefon
        // (regula din spec 15.6). O poza stearsa acum n-ar mai putea reveni.
        curatator.curata()

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `curatarea unui folder gol nu face nimic`() = runTest {
        assertThat(curatator.curata()).isEqualTo(0)
    }
}
