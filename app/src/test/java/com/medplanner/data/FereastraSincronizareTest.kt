package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dozaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class FereastraSincronizareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var outbox: Outbox

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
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

    private suspend fun scrieDoza(id: String, cuZileInUrma: Long, stare: StareDoza) {
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = id,
                    tratamentId = "tr-$id",
                    programatLa = start.minus(Duration.ofDays(cuZileInUrma)).toEpochMilli(),
                    stare = stare,
                )
            )
        )
    }

    @Test
    fun `o doza recenta se trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 5, stare = StareDoza.LUATA)

        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza veche si rezolvata nu se mai trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.LUATA)

        // Nimeni nu consulta de pe al doilea telefon dozele de acum doua luni.
        assertThat(outbox.aduna().doze).isEmpty()
    }

    @Test
    fun `o restanta veche se trimite oricum`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.IN_ASTEPTARE)

        // O doza neconfirmata de acum doua luni e inca o decizie de luat, nu
        // istorie. Ea apare in restante pe ambele telefoane.
        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("d1")
    }

    @Test
    fun `o doza veche si sarita nu se mai trimite`() = runTest {
        scrieDoza("d1", cuZileInUrma = 60, stare = StareDoza.SARITA)

        assertThat(outbox.aduna().doze).isEmpty()
    }

    @Test
    fun `limita e la 30 de zile`() = runTest {
        scrieDoza("inauntru", cuZileInUrma = 29, stare = StareDoza.LUATA)
        scrieDoza("afara", cuZileInUrma = 31, stare = StareDoza.LUATA)

        assertThat(outbox.aduna().doze.map { it.id }).containsExactly("inauntru")
    }
}
