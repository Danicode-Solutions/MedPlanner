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
import com.medplanner.data.sincronizare.CerereSincronizare
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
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
import java.util.concurrent.Executor

/** Cerere falsa: retine motivele, ca sa se vada CE a declansat runda. */
private class CerereFalsa : CerereSincronizare {
    val motive = mutableListOf<String>()
    override fun cere(motiv: String) {
        motive += motiv
    }
}

@RunWith(RobolectricTestRunner::class)
class CerereSincronizareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var cerere: CerereFalsa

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

        cerere = CerereFalsa()
        val doze = dozaRepository(db, ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            cerere = cerere,
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `salvarea unui tratament cere sincronizare`() = runTest {
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )

        assertThat(cerere.motive).contains("editare tratament")
    }

    @Test
    fun `salvarea unei persoane cere sincronizare`() = runTest {
        servicii.salveazaPersoana(persoana(nume = "Maria"))

        assertThat(cerere.motive).contains("salvare persoana")
    }

    @Test
    fun `confirmarea unei doze cere sincronizare`() = runTest {
        servicii.salveazaPersoana(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        ceas.avanseaza(3 * 3600)
        cerere.motive.clear()

        servicii.confirma(db.dozaDao().aleTratamentului("tr-1").first().id)

        // Confirmarea e informatia cea mai urgenta de dus pe celalalt telefon:
        // fara ea, ingrijitorul primeste o alerta pentru o pastila deja luata.
        assertThat(cerere.motive).contains("confirmare")
    }

    @Test
    fun `re-armarea de dupa sincronizare nu cere iar sincronizare`() = runTest {
        servicii.dupaSincronizare()

        // Altfel fiecare runda ar programa urmatoarea runda, la nesfarsit.
        assertThat(cerere.motive).isEmpty()
    }

    @Test
    fun `pornirea aplicatiei cere sincronizare`() = runTest {
        servicii.laPornire("pornire")

        assertThat(cerere.motive).contains("pornire")
    }
}
