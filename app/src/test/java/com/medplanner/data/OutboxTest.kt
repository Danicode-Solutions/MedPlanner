package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class OutboxTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        outbox = Outbox(
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            ceas = ceas,
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scriePersoana(id: String, modificatLa: Long, sincronizatLa: Long?) {
        db.persoanaDao().insereaza(
            persoanaEntity(id = id, modificatLa = modificatLa, sincronizatLa = sincronizatLa)
        )
    }

    @Test
    fun `un rand nesincronizat niciodata e de trimis`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)

        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand modificat dupa ultima sincronizare e de trimis`() = runTest {
        scriePersoana("p1", modificatLa = 200L, sincronizatLa = 100L)

        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand deja sincronizat nu se retrimite`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = 100L)

        assertThat(outbox.aduna().persoane).isEmpty()
    }

    @Test
    fun `randurile sterse logic se trimit, ca stergerea sa ajunga si dincolo`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", modificatLa = 100L, sincronizatLa = null, sters = true)
        )

        // O stergere care nu se replica inseamna un rand care reapare la
        // urmatoarea runda, trimis inapoi de celalalt telefon.
        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }

    @Test
    fun `confirmarea marcheaza randurile si le scoate din outbox`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)
        val lot = outbox.aduna()

        outbox.confirma(lot)

        assertThat(outbox.aduna().persoane).isEmpty()
    }

    @Test
    fun `un rand cu marcaj mai nou decat ceasul nu ramane blocat in outbox`() = runTest {
        // Se intampla dupa o corectie NTP sau o schimbare de fus care da ceasul
        // inapoi: randul a fost scris cand ceasul era inainte.
        scriePersoana("p1", modificatLa = start.toEpochMilli() + 60_000L, sincronizatLa = null)
        val lot = outbox.aduna()

        outbox.confirma(lot)

        // Marcarea la un moment de ceas ar fi lasat `sincronizatLa < modificatLa`
        // adevarat pentru totdeauna: randul s-ar retrimite la fiecare runda, iar
        // doua telefoane s-ar certa la nesfarsit.
        assertThat(outbox.aduna().persoane).isEmpty()
    }

    @Test
    fun `o modificare intre adunare si confirmare nu se pierde`() = runTest {
        scriePersoana("p1", modificatLa = 100L, sincronizatLa = null)
        val lot = outbox.aduna()

        // Utilizatorul editeaza in timp ce lotul e pe drum.
        ceas.avanseaza(60)
        scriePersoana("p1", modificatLa = ceas.acum().toEpochMilli(), sincronizatLa = null)
        outbox.confirma(lot)

        // Confirmarea marcheaza cu momentul adunarii, nu cu „acum": altfel
        // editarea de dupa ar fi declarata trimisa fara sa fi fost.
        assertThat(outbox.aduna().persoane.map { it.id }).containsExactly("p1")
    }
}
