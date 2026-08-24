package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.GospodarieEntity
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dispozitiv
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
class ReplicareDispozitiveTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox
    private lateinit var aplicator: AplicatorRemote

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
        aplicator = AplicatorRemote(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            stare = db.stareSincronizareDao(),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `un dispozitiv nou local intra in outbox`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))

        assertThat(outbox.aduna().dispozitive.map { it.id }).containsExactly("telefonul-meu")
    }

    @Test
    fun `un dispozitiv venit din afara se scrie local`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(
                    dispozitiv("telefonul-mamei", nume = "Telefonul mamei", sincronizatLa = 1L)
                ),
                cursorNou = 1L,
            )
        )

        assertThat(db.dispozitivDao().dupaId("telefonul-mamei")?.nume).isEqualTo("Telefonul mamei")
    }

    @Test
    fun `semnul de viata mai nou castiga`() = runTest {
        db.dispozitivDao().insereaza(
            dispozitiv("telefonul-mamei", ultimaSincronizare = 100L, modificatLa = 100L)
        )

        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(
                    dispozitiv(
                        "telefonul-mamei",
                        ultimaSincronizare = 500L,
                        modificatLa = 500L,
                        sincronizatLa = 500L,
                    )
                ),
                cursorNou = 2L,
            )
        )

        // Fara asta, un ingrijitor ar crede pentru totdeauna ca telefonul mamei
        // n-a mai dat semne de viata de la prima sincronizare.
        assertThat(db.dispozitivDao().dupaId("telefonul-mamei")?.ultimaSincronizare).isEqualTo(500L)
    }

    @Test
    fun `numarul de dispozitive creste dupa replicare, deci rutarea se activeaza`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        assertThat(db.dispozitivDao().numar()).isEqualTo(1)

        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(dispozitiv("telefonul-mamei", sincronizatLa = 1L)),
                cursorNou = 1L,
            )
        )

        // Momentul in care rutarea din Task 2 devine restrictiva: pana acum
        // telefonul suna pentru toata lumea, de acum doar pentru ale lui.
        assertThat(db.dispozitivDao().numar()).isEqualTo(2)
    }

    @Test
    fun `gospodaria se replica si ea`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                gospodarii = listOf(
                    GospodarieEntity(
                        id = "gosp",
                        nume = "Familia",
                        creatDe = "telefonul-mamei",
                        creatLa = 1L,
                        modificatLa = 1L,
                        dispozitivOrigine = "telefonul-mamei",
                        sters = false,
                        sincronizatLa = 1L,
                    )
                ),
                cursorNou = 1L,
            )
        )

        assertThat(db.gospodarieDao().dupaId("gosp")?.nume).isEqualTo("Familia")
    }

    @Test
    fun `un dispozitiv aplicat nu se retrimite inapoi`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                dispozitive = listOf(dispozitiv("telefonul-mamei", modificatLa = 100L)),
                cursorNou = 1L,
            )
        )

        assertThat(outbox.aduna().dispozitive).isEmpty()
    }
}
