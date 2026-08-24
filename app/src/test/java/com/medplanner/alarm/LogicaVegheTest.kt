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
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dispozitiv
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

@RunWith(RobolectricTestRunner::class)
class LogicaVegheTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var logica: LogicaVeghe
    private lateinit var dispozitive: DispozitivRepository
    private lateinit var programatorVeghe: ProgramatorVegheFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-fiului"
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

        val doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, eu)
        programatorVeghe = ProgramatorVegheFals()
        val motorVeghe = MotorVeghe(doze, dispozitive, programatorVeghe, ceas)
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
        logica = LogicaVeghe(doze, dispozitive, motorVeghe, ceas)

        dispozitive.seteazaIngrijitor(true)
    }

    @After
    fun inchide() = db.close()

    private suspend fun mariaCuDoza(proprietar: String?, ultimaSincronizare: Long?) {
        proprietar?.let {
            db.dispozitivDao().insereaza(dispozitiv(it, ultimaSincronizare = ultimaSincronizare))
        }
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-1", nume = "Maria", modificatLa = 1L, sincronizatLa = null)
                .copy(escaladareMinute = 30, dispozitivProprietarId = proprietar)
        )
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
                .copy(denumire = "Nolpaza")
        )
    }

    @Test
    fun `o doza neconfirmata la ora vegherii produce o alerta`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        ceas.avanseaza(3 * 3600) // 09:00 — trecut de 08:30

        val alerte = logica.declansat()

        assertThat(alerte.map { it.text })
            .containsExactly("Maria nu a confirmat Nolpaza de la 08:00.")
    }

    @Test
    fun `o doza confirmata stinge veghea fara sa afiseze nimic`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        val doza = db.dozaDao().aleTratamentului("tr-1").first().id
        ceas.avanseaza(3 * 3600)
        servicii.confirma(doza)

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `o doza sarita stinge veghea la fel`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        val doza = db.dozaDao().aleTratamentului("tr-1").first().id
        ceas.avanseaza(3 * 3600)
        servicii.sari(doza)

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `un telefon nesincronizat de mult schimba textul alertei`() = runTest {
        mariaCuDoza(
            proprietar = "telefonul-mariei",
            ultimaSincronizare = start.minusSeconds(3 * 3600).toEpochMilli(),
        )
        ceas.avanseaza(3 * 3600)

        val alerte = logica.declansat()

        // Ingrijitorul trebuie sa sune si sa intrebe de telefon, nu de pastila.
        assertThat(alerte.single().text).contains("nu s-a sincronizat")
    }

    @Test
    fun `un telefon proaspat sincronizat da formularea simpla`() = runTest {
        mariaCuDoza(
            proprietar = "telefonul-mariei",
            ultimaSincronizare = start.plusSeconds(2 * 3600).toEpochMilli(),
        )
        ceas.avanseaza(3 * 3600)

        assertThat(logica.declansat().single().text).contains("nu a confirmat")
    }

    @Test
    fun `o veghe viitoare nu produce nimic acum`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        // E 06:00; veghea e la 08:30.

        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `declansarea re-armeaza veghea urmatoare`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(denumire = "Concor")
        )
        ceas.avanseaza(3 * 3600)
        programatorVeghe.simuleazaPierdere()

        logica.declansat()

        // Lantul de veghi trebuie sa continue, exact ca lantul de alarme.
        assertThat(programatorVeghe.armata()?.laMomentul)
            .isEqualTo(LocalDateTime.of(2026, 9, 1, 20, 30).atZone(ZONA_RO).toInstant())
    }

    @Test
    fun `un telefon care nu mai e ingrijitor nu mai afiseaza nimic`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        ceas.avanseaza(3 * 3600)
        dispozitive.seteazaIngrijitor(false)

        // Fara verificarea rolului, un telefon care a renuntat ar continua sa
        // alerteze pana la repornire.
        assertThat(logica.declansat()).isEmpty()
    }

    @Test
    fun `doua persoane neconfirmate produc doua alerte`() = runTest {
        mariaCuDoza(proprietar = null, ultimaSincronizare = null)
        db.persoanaDao().insereaza(
            persoanaEntity(id = "pers-2", nume = "Ion", modificatLa = 1L, sincronizatLa = null)
                .copy(escaladareMinute = 30)
        )
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(8, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(persoanaId = "pers-2", denumire = "Concor")
        )
        ceas.avanseaza(3 * 3600)

        val alerte = logica.declansat()

        assertThat(alerte).hasSize(2)
        assertThat(alerte.map { it.text }).containsExactly(
            "Maria nu a confirmat Nolpaza de la 08:00.",
            "Ion nu a confirmat Concor de la 08:00.",
        )
    }
}
