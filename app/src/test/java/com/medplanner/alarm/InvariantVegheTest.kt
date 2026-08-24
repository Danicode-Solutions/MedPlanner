package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.escaladare.CandidatVeghe
import com.medplanner.domain.escaladare.urmatoareaVeghe
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoanaEntity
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

/**
 * Al doilea invariant al proiectului:
 *
 *     Daca acest dispozitiv e ingrijitor, exista exact o veghe armata, si ea
 *     corespunde primei scadente de veghe. Daca nu e, nu exista nicio veghe.
 *
 * Aceeasi forma ca InvariantAlarmaTest, si aceeasi valoare: aproape orice defect
 * de programare a vegherii incalca propozitia.
 */
@RunWith(RobolectricTestRunner::class)
class InvariantVegheTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var dispozitive: DispozitivRepository
    private lateinit var programatorVeghe: ProgramatorVegheFals
    private lateinit var motorVeghe: MotorVeghe

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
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

        doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
        programatorVeghe = ProgramatorVegheFals()
        motorVeghe = MotorVeghe(doze, dispozitive, programatorVeghe, ceas)

        servicii = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, eu),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, eu),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, eu),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            veghe = motorVeghe,
        )

        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 1L, sincronizatLa = null)
                .copy(escaladareMinute = 30)
        )
    }

    @After
    fun inchide() = db.close()

    /** Propozitia, verificata dupa fiecare mutatie. */
    private suspend fun verificaInvariantul() {
        val suntIngrijitor = dispozitive.alMeu()?.esteIngrijitor == true
        val asteptata = urmatoareaVeghe(
            doze.deVegheat().map {
                CandidatVeghe(
                    dozaId = it.doza.id,
                    oraEfectiva = Instant.ofEpochMilli(it.doza.amanatPanaLa ?: it.doza.programatLa),
                    escaladareMinute = it.escaladareMinute,
                )
            },
            ceas.acum(),
        )

        if (!suntIngrijitor || asteptata == null) {
            assertThat(programatorVeghe.armata()).isNull()
            return
        }

        val armata = programatorVeghe.armata()
        assertThat(armata).isNotNull()
        assertThat(armata!!.dozaId).isEqualTo(asteptata.dozaId)
        assertThat(armata.laMomentul).isEqualTo(asteptata.vegheLa)
    }

    private suspend fun creeazaTratament() = servicii.salveazaTratament(
        tratamentProgramat(
            ore = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
            dataStart = LocalDate.of(2026, 9, 1),
        )
    )

    @Test
    fun `fara sa fiu ingrijitor nu armez nicio veghe`() = runTest {
        creeazaTratament()

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `ca ingrijitor armez prima scadenta de veghe`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()

        verificaInvariantul()
        // Doza de la 08:00 plus 30 de minute de escaladare.
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(LocalDateTime.of(2026, 9, 1, 8, 30).atZone(ZONA_RO).toInstant())
    }

    @Test
    fun `o confirmare muta veghea la doza urmatoare`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.confirma(prima)

        verificaInvariantul()
        // Nu mai e nimic de vegheat la 08:00; urmatoarea e a dozei de la 20:00.
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(LocalDateTime.of(2026, 9, 1, 20, 30).atZone(ZONA_RO).toInstant())
    }

    @Test
    fun `o sarire muta veghea la fel ca o confirmare`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.sari(prima)

        verificaInvariantul()
    }

    @Test
    fun `o amanare muta si veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        ceas.avanseaza(3 * 3600) // 09:00, doza de la 08:00 e restanta
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id

        servicii.amana(prima, 15)

        // Veghea urmeaza ora efectiva, nu cea programata: amanarea la 09:15
        // impinge veghea la 09:45.
        verificaInvariantul()
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(ceas.acum().plusSeconds(45 * 60))
    }

    @Test
    fun `stergerea tratamentului stinge veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()

        servicii.stergeTratament("tr-1")

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `o persoana fara escaladare nu produce nicio veghe`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 2L, sincronizatLa = null)
                .copy(escaladareMinute = null)
        )
        creeazaTratament()

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `renuntarea la rolul de ingrijitor dezarmeaza veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        assertThat(programatorVeghe.armata()).isNotNull()

        dispozitive.seteazaIngrijitor(false)
        motorVeghe.rearmeaza("test")

        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNull()
    }

    @Test
    fun `sincronizarea re-armeaza si veghea`() = runTest {
        dispozitive.seteazaIngrijitor(true)
        creeazaTratament()
        programatorVeghe.simuleazaPierdere()

        servicii.dupaSincronizare()

        // O doza confirmata pe celalalt telefon schimba ce trebuie vegheat aici.
        verificaInvariantul()
        assertThat(programatorVeghe.armata()).isNotNull()
    }

    @Test
    fun `veghea nu atinge alarma de doza`() = runTest {
        val programatorDoza = ProgramatorFals()
        val serviciiCuAmbele = ServiciiDoze(
            doze = doze,
            tratamente = TratamentRepository(db.tratamentDao(), ceas, eu),
            persoane = PersoanaRepository(db.persoanaDao(), ceas, eu),
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, eu),
            motor = MotorAlarme(doze, programatorDoza, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
            veghe = motorVeghe,
        )
        dispozitive.seteazaIngrijitor(true)

        serviciiCuAmbele.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )

        // Doua motoare independente. Cel de doza si-a facut treaba, cel de veghe
        // pe a lui, si niciunul nu l-a sters pe celalalt.
        assertThat(programatorDoza.armata()).isNotNull()
        assertThat(programatorVeghe.armata()).isNotNull()
        assertThat(programatorDoza.armata()?.laMomentul)
            .isNotEqualTo(programatorVeghe.armata()?.laMomentul)
    }
}
