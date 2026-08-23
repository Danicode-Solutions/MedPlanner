package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.TiparZile
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class RegeneratorDozeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var regenerator: RegeneratorDoze
    private lateinit var tratamente: TratamentRepository

    /** Marti, 1 septembrie 2026, ora 12:00, ora Romaniei. */
    private val acum: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(acum)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp-fix"
        override val gospodarieId = "gosp-fix"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate)
    }

    @After
    fun inchide() = db.close()

    private val laOra20 = tratamentProgramat(
        ore = listOf(LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Test
    fun `regenerarea creeaza doze pe tot orizontul`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        val doze = db.dozaDao().aleTratamentului(laOra20.id)
        assertThat(doze).hasSize(15) // ziua curenta plus 14 zile de orizont
    }

    @Test
    fun `regenerarea nu creeaza doze in trecut`() = runTest {
        val tratamentDeIeri = laOra20.copy(dataStart = LocalDate.of(2026, 8, 25))
        tratamente.salveaza(tratamentDeIeri)
        regenerator.regenereaza(tratamentDeIeri.id)

        val doze = db.dozaDao().aleTratamentului(tratamentDeIeri.id)
        assertThat(doze.map { it.programatLa }.minOrNull()).isGreaterThan(acum.toEpochMilli())
    }

    @Test
    fun `a doua regenerare nu schimba nimic`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)
        val dupaPrima = db.dozaDao().aleTratamentului(laOra20.id).map { it.id }.toSet()

        regenerator.regenereaza(laOra20.id)
        val dupaADoua = db.dozaDao().aleTratamentului(laOra20.id).map { it.id }.toSet()

        assertThat(dupaADoua).isEqualTo(dupaPrima)
    }

    @Test
    fun `mutarea orei pastreaza istoricul confirmat si rescrie doar viitorul`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        // Confirma prima doza, apoi avanseaza ceasul cu o zi.
        val prima = db.dozaDao().aleTratamentului(laOra20.id).first()
        db.dozaDao().actualizeaza(prima.copy(stare = StareDoza.LUATA, confirmatLa = acum.toEpochMilli()))
        ceas.avanseaza(24 * 3600)

        // Muta tratamentul de la 20:00 la 21:00.
        tratamente.salveaza(
            laOra20.copy(
                program = Program.Programat(
                    ore = listOf(LocalTime.of(21, 0)),
                    tipar = TiparZile.ZILNIC,
                ),
            )
        )
        regenerator.regenereaza(laOra20.id)

        val doze = db.dozaDao().aleTratamentului(laOra20.id)
        val confirmata = doze.single { it.id == prima.id }

        assertThat(confirmata.stare).isEqualTo(StareDoza.LUATA)
        assertThat(confirmata.programatLocal.toLocalTime()).isEqualTo(LocalTime.of(20, 0))

        // Orizontul de la 2 septembrie acopera 15 zile, toate mutate la ora noua.
        val inAsteptare = doze.filter { it.stare == StareDoza.IN_ASTEPTARE }
        assertThat(inAsteptare).hasSize(15)
        assertThat(inAsteptare.map { it.programatLocal.toLocalTime() }.toSet())
            .containsExactly(LocalTime.of(21, 0))
    }

    @Test
    fun `restantele supravietuiesc regenerarii in baza`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)

        // Trec trei zile fara nicio confirmare.
        ceas.avanseaza(3 * 24 * 3600)
        regenerator.regenereaza(laOra20.id)

        val restante = db.dozaDao().ratateNedeclansate(ceas.acum().toEpochMilli())
        assertThat(restante).hasSize(3)
        assertThat(restante.map { it.stare }).containsExactly(
            StareDoza.IN_ASTEPTARE, StareDoza.IN_ASTEPTARE, StareDoza.IN_ASTEPTARE,
        )
    }

    @Test
    fun `un tratament sters isi pierde dozele viitoare`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)
        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isNotEmpty()

        tratamente.sterge(laOra20.id)
        regenerator.regenereaza(laOra20.id)

        // Regeneratorul trebuie sa vada si tratamentele sterse logic. Altfel
        // `dupaId` returneaza null, regenerarea iese devreme, iar dozele raman
        // in baza — adica un tratament sters continua sa sune.
        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isEmpty()
    }

    @Test
    fun `un tratament dezactivat nu mai produce doze viitoare`() = runTest {
        tratamente.salveaza(laOra20)
        regenerator.regenereaza(laOra20.id)
        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isNotEmpty()

        tratamente.salveaza(laOra20.copy(activ = false))
        regenerator.regenereaza(laOra20.id)

        assertThat(db.dozaDao().aleTratamentului(laOra20.id)).isEmpty()
    }
}
