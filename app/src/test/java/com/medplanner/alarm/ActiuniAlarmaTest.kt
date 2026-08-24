package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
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
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
class ActiuniAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var actiuni: LogicaActiuni
    private lateinit var servicii: ServiciiDoze
    private lateinit var programator: ProgramatorFals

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
        val doze = dozaRepository(db, ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        actiuni = LogicaActiuni(servicii)
    }

    @After
    fun inchide() = db.close()

    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id

    @Test
    fun `am luat confirma toate dozele din grup`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(tratament.copy(id = "tr-2", denumire = "Altul"))
        val grup = db.dozaDao()
            .scadenteIntre(ceas.acum().toEpochMilli(), ceas.acum().plusSeconds(3 * 3600).toEpochMilli())
            .map { it.id }
        assertThat(grup).hasSize(2)

        actiuni.executa(LogicaActiuni.AM_LUAT, grup)

        grup.forEach {
            assertThat(db.dozaDao().dupaId(it)?.stare).isEqualTo(StareDoza.LUATA)
        }
    }

    @Test
    fun `amanarea de cincisprezece minute muta ora efectiva`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        val inainte = db.dozaDao().dupaId(id)!!.programatLa

        actiuni.executa("${LogicaActiuni.AMANA}:15", listOf(id))

        val dupa = db.dozaDao().dupaId(id)!!
        assertThat(dupa.amanatPanaLa).isEqualTo(ceas.acum().plusSeconds(15 * 60).toEpochMilli())
        assertThat(dupa.programatLa).isEqualTo(inainte)
    }

    @Test
    fun `amanarea creste contorul de amanari`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id))
        actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id))

        assertThat(db.dozaDao().dupaId(id)?.numarAmanari).isEqualTo(2)
    }

    @Test
    fun `amanarea a cincea oara functioneaza in continuare`() = runTest {
        // Decizie de produs: amanarile NU sunt limitate ca numar. O limita ar taia
        // insistenta exact cand e cel mai necesara.
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        repeat(5) { actiuni.executa("${LogicaActiuni.AMANA}:30", listOf(id)) }

        assertThat(db.dozaDao().dupaId(id)?.stare).isEqualTo(StareDoza.IN_ASTEPTARE)
        assertThat(db.dozaDao().dupaId(id)?.numarAmanari).isEqualTo(5)
    }

    @Test
    fun `sar peste marcheaza dozele ca sarite`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()

        actiuni.executa(LogicaActiuni.SAR, listOf(id))

        assertThat(db.dozaDao().dupaId(id)?.stare).isEqualTo(StareDoza.SARITA)
    }

    @Test
    fun `dupa orice actiune alarma ramane corect armata`() = runTest {
        servicii.salveazaTratament(tratament)
        actiuni.executa(LogicaActiuni.AM_LUAT, listOf(primaDoza()))

        val urmatoarea = db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())
        assertThat(programator.armata()?.dozaId).isEqualTo(urmatoarea?.id)
    }
}
