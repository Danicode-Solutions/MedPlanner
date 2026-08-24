package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class IstoricDaoTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        val persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )

        persoane.salveaza(persoana(id = "pers-1", nume = "Maria"))
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-1",
                ore = listOf(LocalTime.of(8, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(9, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(persoanaId = "pers-2", denumire = "Concor")
        )
    }

    @After
    fun inchide() = db.close()

    private fun fereastra(): Pair<Instant, Instant> =
        ceas.acum().minus(Duration.ofDays(30)) to ceas.acum().plus(Duration.ofDays(1))

    @Test
    fun `fara filtru istoricul aduce dozele tuturor persoanelor`() = runTest {
        val (de, panaLa) = fereastra()

        val randuri = doze.istoric(null, de, panaLa).first()

        assertThat(randuri.map { it.numePersoana }.toSet()).containsExactly("Maria", "Ion")
    }

    @Test
    fun `cu filtru istoricul aduce doar dozele persoanei cerute`() = runTest {
        val (de, panaLa) = fereastra()

        val randuri = doze.istoric("pers-2", de, panaLa).first()

        assertThat(randuri.map { it.numePersoana }.toSet()).containsExactly("Ion")
        assertThat(randuri.map { it.denumire }.toSet()).containsExactly("Concor")
    }

    @Test
    fun `istoricul e ordonat descrescator, cel mai recent primul`() = runTest {
        val (de, panaLa) = fereastra()

        val momente = doze.istoric(null, de, panaLa).first().map { it.doza.programatLa }

        assertThat(momente).isInOrder(compareByDescending<Long> { it })
    }

    @Test
    fun `dozele din afara ferestrei nu apar`() = runTest {
        // Fereastra de o ora in urma nu poate contine doza de la 08:00 de maine.
        val randuri = doze.istoric(null, ceas.acum().minus(Duration.ofHours(1)), ceas.acum()).first()

        assertThat(randuri).isEmpty()
    }

    @Test
    fun `un tratament sters isi ia dozele cu el din istoric`() = runTest {
        val (de, panaLa) = fereastra()
        assertThat(doze.istoric(null, de, panaLa).first()).isNotEmpty()

        servicii.stergeTratament("tr-1")

        // JOIN-ul poarta sters = 0 pe ambele tabele: altfel randurile orfane ar
        // ramane vizibile pe ecran, fara denumire de tratament.
        val ramase = doze.istoric(null, de, panaLa).first()
        assertThat(ramase.map { it.denumire }.toSet()).doesNotContain("Test")
    }
}
