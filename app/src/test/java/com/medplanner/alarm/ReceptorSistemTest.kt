package com.medplanner.alarm

import android.content.Context
import android.content.Intent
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
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class ReceptorSistemTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var logicaSistem: LogicaSistem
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
        logicaSistem = LogicaSistem(servicii, jurnal)
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `pornirea telefonului re-armeaza alarma pierduta`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        logicaSistem.laEveniment(Intent.ACTION_BOOT_COMPLETED)

        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `pornirea se inregistreaza in jurnal`() = runTest {
        logicaSistem.laEveniment(Intent.ACTION_BOOT_COMPLETED)

        val tipuri = jurnal.evenimente(Duration.ofDays(1)).map { it.tip }
        assertThat(tipuri).contains(TipEvenimentAlarma.PORNIRE_SISTEM)
    }

    @Test
    fun `schimbarea fusului se inregistreaza cu tipul ei`() = runTest {
        logicaSistem.laEveniment(Intent.ACTION_TIMEZONE_CHANGED)

        val tipuri = jurnal.evenimente(Duration.ofDays(1)).map { it.tip }
        assertThat(tipuri).contains(TipEvenimentAlarma.SCHIMBARE_FUS)
    }

    @Test
    fun `schimbarea fusului regenereaza dozele viitoare`() = runTest {
        servicii.salveazaTratament(tratament)
        val inainte = db.dozaDao().aleTratamentului(tratament.id).map { it.programatLa }

        ceas.schimbaZona(ZoneId.of("Europe/London"))
        logicaSistem.laEveniment(Intent.ACTION_TIMEZONE_CHANGED)

        val dupa = db.dozaDao().aleTratamentului(tratament.id).map { it.programatLa }
        assertThat(dupa).isNotEqualTo(inainte)
    }

    @Test
    fun `actualizarea aplicatiei re-armeaza`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere()

        logicaSistem.laEveniment(Intent.ACTION_MY_PACKAGE_REPLACED)

        assertThat(programator.armata()).isNotNull()
    }

    // Alarma era deja armata pentru doza potrivita, dar inexact (fara permisiune).
    // Fara re-armarea fortata ar ramane inexacta pana la urmatoarea schimbare.
    @Test
    fun `acordarea permisiunii de alarme exacte re-armeaza aceeasi doza`() = runTest {
        servicii.salveazaTratament(tratament)
        val inainte = programator.armata()
        val armariInainte = programator.armari.size

        logicaSistem.laEveniment(LogicaSistem.ACTIUNE_PERMISIUNE_ALARME_EXACTE)

        assertThat(programator.armari).hasSize(armariInainte + 1)
        assertThat(programator.armata()).isEqualTo(inainte)
    }

    @Test
    fun `acordarea permisiunii fara nicio doza nu armeaza nimic`() = runTest {
        logicaSistem.laEveniment(LogicaSistem.ACTIUNE_PERMISIUNE_ALARME_EXACTE)

        assertThat(programator.armari).isEmpty()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `o actiune necunoscuta nu face nimic`() = runTest {
        logicaSistem.laEveniment("ceva.aiurea")
        assertThat(jurnal.evenimente(Duration.ofDays(1))).isEmpty()
    }
}
