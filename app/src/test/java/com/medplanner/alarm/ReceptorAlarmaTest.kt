package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.tratamentProgramat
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

@RunWith(RobolectricTestRunner::class)
class ReceptorAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var logica: LogicaDeclansare
    private lateinit var jurnal: JurnalAlarme
    private lateinit var programator: ProgramatorFals
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(14, 0), LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        programator = ProgramatorFals()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        val doze = dozaRepository(db, ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, jurnal, ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        logica = LogicaDeclansare(servicii, jurnal)
    }

    @After
    fun inchide() = db.close()

    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id

    @Test
    fun `declansarea marcheaza doza ca sunata`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(id, start.plusSeconds(2 * 3600))

        assertThat(db.dozaDao().dupaId(id)?.declansatLa).isNotNull()
    }

    @Test
    fun `doza ramane in asteptare dupa declansare`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(id, ceas.acum())

        assertThat(db.dozaDao().dupaId(id)?.stare).isEqualTo(StareDoza.IN_ASTEPTARE)
    }

    @Test
    fun `declansarea se inregistreaza in jurnal cu intarzierea reala`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        val planificat = ceas.acum().plusSeconds(2 * 3600)
        ceas.avanseaza(2 * 3600 + 300) // cinci minute intarziere

        logica.declansat(id, planificat)

        val eveniment = jurnal.evenimente(Duration.ofDays(1))
            .single { it.tip == TipEvenimentAlarma.DECLANSATA }
        assertThat(eveniment.deltaMs).isEqualTo(300_000L)
    }

    @Test
    fun `declansarea armeaza urmatoarea doza`() = runTest {
        servicii.salveazaTratament(tratament)
        val prima = primaDoza()
        ceas.avanseaza(2 * 3600)

        logica.declansat(prima, ceas.acum())

        val armata = programator.armata()
        assertThat(armata).isNotNull()
        assertThat(armata!!.dozaId).isNotEqualTo(prima)
    }

    @Test
    fun `o doza inexistenta nu produce exceptie`() = runTest {
        // Cazul apare daca doza a fost stearsa intre armare si declansare:
        // utilizatorul sterge tratamentul la 07:59, alarma de la 08:00 suna oricum.
        logica.declansat("inexistent", ceas.acum())
    }
}
