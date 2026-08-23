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
import com.medplanner.domain.model.Program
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

/**
 * Invariantul central al fazei 1B.
 *
 * Dupa FIECARE mutatie posibila se verifica o singura propozitie:
 *
 *     Exista exact o alarma armata, si ea corespunde primei doze scadente.
 *
 * Aproape orice defect de programare a alarmelor incalca aceasta propozitie,
 * ceea ce face testul disproportionat de valoros fata de costul lui.
 */
@RunWith(RobolectricTestRunner::class)
class InvariantAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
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
        doze = DozaRepository(db.dozaDao(), ceas)
        val jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, jurnal, ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
    }

    @After
    fun inchide() = db.close()

    /** Propozitia. Se apeleaza dupa fiecare mutatie din fiecare test. */
    private suspend fun verificaInvariantul() {
        val urmatoarea = doze.urmatoareaScadenta()
        val armata = programator.armata()

        if (urmatoarea == null) {
            assertThat(armata).isNull()
        } else {
            assertThat(armata).isNotNull()
            assertThat(armata!!.dozaId).isEqualTo(urmatoarea.id)
            assertThat(armata.laMomentul).isEqualTo(urmatoarea.oraEfectiva)
        }
    }

    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id

    @Test
    fun `dupa crearea unui tratament`() = runTest {
        servicii.salveazaTratament(tratament)
        verificaInvariantul()
        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `dupa confirmarea unei doze`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.confirma(primaDoza())
        verificaInvariantul()
    }

    @Test
    fun `dupa amanarea unei doze`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.amana(primaDoza(), 15)
        verificaInvariantul()
    }

    @Test
    fun `dupa amanare repetata`() = runTest {
        servicii.salveazaTratament(tratament)
        val id = primaDoza()
        repeat(4) { servicii.amana(id, 30) }
        verificaInvariantul()
    }

    @Test
    fun `dupa marcarea unei doze ca sarita`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.sari(primaDoza())
        verificaInvariantul()
    }

    @Test
    fun `dupa editarea orelor tratamentului`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(
            tratament.copy(
                program = Program.Programat(listOf(LocalTime.of(13, 0)), TiparZile.ZILNIC)
            )
        )
        verificaInvariantul()
    }

    @Test
    fun `dupa dezactivarea tratamentului nu mai exista alarma`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.salveazaTratament(tratament.copy(activ = false))

        verificaInvariantul()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `dupa stergerea tratamentului nu mai exista alarma`() = runTest {
        servicii.salveazaTratament(tratament)
        servicii.stergeTratament(tratament.id)

        verificaInvariantul()
        // Un tratament sters nu are voie sa mai sune. Fara aceasta aserttiune,
        // invariantul singur ar trece si cu doze ramase in urma stergerii.
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `dupa pornirea telefonului`() = runTest {
        servicii.salveazaTratament(tratament)
        programator.simuleazaPierdere() // repornirea curata alarmele AlarmManager
        servicii.laPornire("BOOT_COMPLETED")

        verificaInvariantul()
        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `dupa trecerea timpului peste mai multe doze`() = runTest {
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 24 * 3600)
        servicii.laPornire("deschidere aplicatie")
        verificaInvariantul()
    }

    @Test
    fun `dupa confirmarea tuturor dozelor din orizont`() = runTest {
        servicii.salveazaTratament(tratament)
        db.dozaDao().aleTratamentului(tratament.id).forEach { servicii.confirma(it.id) }

        verificaInvariantul()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `doua tratamente concureaza corect pentru alarma`() = runTest {
        servicii.salveazaTratament(tratament)
        val altul = tratamentProgramat(
            id = "tr-2",
            ore = listOf(LocalTime.of(13, 0)),
            dataStart = LocalDate.of(2026, 9, 1),
        )
        servicii.salveazaTratament(altul)

        verificaInvariantul()
        // Cel de la 13:00 e mai apropiat decat cel de la 14:00.
        val armata = programator.armata()!!
        val doza = db.dozaDao().dupaId(armata.dozaId)!!
        assertThat(doza.tratamentId).isEqualTo("tr-2")
    }
}
