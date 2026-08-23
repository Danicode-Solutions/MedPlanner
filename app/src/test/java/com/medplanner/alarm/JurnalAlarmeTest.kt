package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class JurnalAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var jurnal: JurnalAlarme

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `o declansare la fix are intarziere zero`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        val eveniment = jurnal.evenimente(Duration.ofDays(1)).single()
        assertThat(eveniment.deltaMs).isEqualTo(0L)
    }

    @Test
    fun `o declansare intarziata isi retine intarzierea`() = runTest {
        ceas.avanseaza(420) // 7 minute, cazul clasic de gatuire in Doze
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        assertThat(jurnal.evenimente(Duration.ofDays(1)).single().deltaMs).isEqualTo(420_000L)
    }

    @Test
    fun `rezumatul separa declansarile la timp de cele intarziate`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")
        ceas.avanseaza(600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d2", ceas.acum().minusSeconds(600), "test")

        val rezumat = jurnal.rezumat(Duration.ofDays(7))

        assertThat(rezumat.declansate).isEqualTo(2)
        assertThat(rezumat.laTimp).isEqualTo(1)
        assertThat(rezumat.intarziate).isEqualTo(1)
        assertThat(rezumat.intarziereMaximaMs).isEqualTo(600_000L)
    }

    @Test
    fun `o intarziere sub un minut se considera la timp`() = runTest {
        ceas.avanseaza(30)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "test")

        assertThat(jurnal.rezumat(Duration.ofDays(1)).laTimp).isEqualTo(1)
    }

    @Test
    fun `reparatiile cainelui de paza se numara separat`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.RATATA_REPARATA, "d1", start, "paza")
        jurnal.inregistreaza(TipEvenimentAlarma.ARMATA, "d1", start, "paza")

        val rezumat = jurnal.rezumat(Duration.ofDays(7))
        assertThat(rezumat.recuperate).isEqualTo(1)
        assertThat(rezumat.declansate).isEqualTo(0)
    }

    @Test
    fun `evenimentele mai vechi decat fereastra nu apar`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "vechi", start, "test")
        ceas.avanseaza(3 * 24 * 3600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "nou", ceas.acum(), "test")

        val recente = jurnal.evenimente(Duration.ofDays(1))
        assertThat(recente.map { it.dozaId }).containsExactly("nou")
    }

    @Test
    fun `curatarea sterge evenimentele mai vechi de treizeci de zile`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "vechi", start, "test")
        ceas.avanseaza(31L * 24 * 3600)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "nou", ceas.acum(), "test")

        jurnal.curata()

        assertThat(jurnal.evenimente(Duration.ofDays(365)).map { it.dozaId }).containsExactly("nou")
    }
}
