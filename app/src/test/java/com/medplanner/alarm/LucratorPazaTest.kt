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
import com.medplanner.domain.alarma.AlarmaProgramata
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
class LucratorPazaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var logicaPaza: LogicaPaza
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
        val motor = MotorAlarme(doze, programator, jurnal, ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = motor,
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        logicaPaza = LogicaPaza(doze, programator, motor, jurnal, ceas)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `o alarma armata corect nu se atinge`() = runTest {
        servicii.salveazaTratament(tratament)
        val armariInainte = programator.armari.size

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isFalse()
        assertThat(programator.armari).hasSize(armariInainte)
    }

    @Test
    fun `o alarma pierduta se re-armeaza si se jurnalizeaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isTrue()
        assertThat(programator.armata()).isNotNull()
        assertThat(jurnal.evenimente(Duration.ofDays(1)).map { it.tip })
            .contains(TipEvenimentAlarma.RATATA_REPARATA)
    }

    @Test
    fun `o alarma armata pentru alta doza decat cea scadenta se corecteaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.armeaza(AlarmaProgramata("gresit", ceas.acum().plusSeconds(99999)))

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.alarmaReparata).isTrue()
        assertThat(programator.armata()?.dozaId).isNotEqualTo("gresit")
    }

    @Test
    fun `dozele cu ora trecuta care nu au sunat sunt raportate`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 3600) // trece de doza de la 14:00

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.ratateGasite).isEqualTo(1)
    }

    @Test
    fun `o doza ratata de mai putin de treizeci de minute se suna acum`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(2 * 3600 + 600) // 14:00 plus zece minute

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.deSunatAcum).hasSize(1)
    }

    @Test
    fun `o doza ratata de trei ore nu mai suna, doar se raporteaza`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(5 * 3600) // cu mult peste fereastra de 30 de minute

        val raport = logicaPaza.verificaSiRepara()

        assertThat(raport.ratateGasite).isAtLeast(1)
        assertThat(raport.deSunatAcum).isEmpty()
    }
}
