package com.medplanner.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.comun.Culori
import com.medplanner.ui.persoane.ModelPersoane
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ModelPersoaneTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        programator = ProgramatorFals()
        doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
    }

    @After
    fun inchide() = db.close()

    private fun creeazaModel() = ModelPersoane(persoane, doze, servicii, ceas, identitate)

    @Test
    fun `lista e goala la inceput`() = runTest {
        assertThat(creeazaModel().stare.value).isEmpty()
    }

    @Test
    fun `o persoana adaugata primeste initiala din nume`() = runTest {
        val model = creeazaModel()

        model.adauga("maria", Culori.PALETA.first())

        val adaugata = model.stare.value.single().persoana
        assertThat(adaugata.nume).isEqualTo("maria")
        assertThat(adaugata.initiala).isEqualTo("M")
    }

    @Test
    fun `numele se curata de spatii`() = runTest {
        val model = creeazaModel()

        model.adauga("  Ion  ", Culori.PALETA.first())

        assertThat(model.stare.value.single().persoana.nume).isEqualTo("Ion")
    }

    @Test
    fun `rezumatul numara dozele de azi, cele luate si restantele`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(
                ore = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        ceas.avanseaza(6 * 3600) // e 12:00; doza de la 08:00 a devenit restanta

        val model = creeazaModel()
        val rezumat = model.stare.value.single()

        assertThat(rezumat.dozeAzi).isEqualTo(3)
        assertThat(rezumat.luateAzi).isEqualTo(0)
        assertThat(rezumat.restante).isEqualTo(1)
    }

    @Test
    fun `arhivarea unei persoane ii opreste tratamentele si dozele viitoare`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(
                ore = listOf(LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        assertThat(db.dozaDao().aleTratamentului("tr-1")).isNotEmpty()

        servicii.arhiveazaPersoana("pers-1")

        // Altfel „arhivat" ar insemna doar „ascuns din lista", iar alarmele ar
        // continua sa sune pentru cineva care nu mai locuieste aici.
        assertThat(db.tratamentDao().dupaId("tr-1")?.activ).isFalse()
        assertThat(db.dozaDao().aleTratamentului("tr-1")).isEmpty()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `persoana arhivata ramane in lista, marcata ca inactiva`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()

        servicii.arhiveazaPersoana("pers-1")

        val rezumat = model.stare.value.single()
        assertThat(rezumat.persoana.activa).isFalse()
    }

    @Test
    fun `reactivarea nu reporneste automat tratamentele`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(20, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        servicii.arhiveazaPersoana("pers-1")

        servicii.reactiveazaPersoana("pers-1")

        // Care tratamente mai sunt valabile e o decizie medicala, nu una de interfata.
        assertThat(db.persoanaDao().dupaId("pers-1")?.activa).isTrue()
        assertThat(db.tratamentDao().dupaId("tr-1")?.activ).isFalse()
    }

    @Test
    fun `paleta da culori diferite pentru persoane diferite`() {
        val prima = Culori.urmatoarea(emptyList())
        val aDoua = Culori.urmatoarea(listOf(prima))

        assertThat(aDoua).isNotEqualTo(prima)
    }
}
