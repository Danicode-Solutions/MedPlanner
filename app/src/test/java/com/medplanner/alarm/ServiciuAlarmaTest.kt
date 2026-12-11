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
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.TiparZile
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

@RunWith(RobolectricTestRunner::class)
class ServiciuAlarmaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var pregatire: PregatireAlarma
    private lateinit var servicii: ServiciiDoze
    private lateinit var persoane: PersoanaRepository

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
        val doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        pregatire = PregatireAlarma(doze, persoane, tratamente)
    }

    @After
    fun inchide() = db.close()

    private suspend fun primaDoza(): String =
        db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())!!.id

    @Test
    fun `o singura doza produce un rand cu numele persoanei si al medicamentului`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza", doza = "1 pastila"))
        val id = primaDoza()

        val continut = pregatire.continut(id)!!

        assertThat(continut.randuri).hasSize(1)
        assertThat(continut.randuri.single().text).contains("Maria")
        assertThat(continut.randuri.single().text).contains("Nolpaza")
        assertThat(continut.randuri.single().text).contains("1 pastila")
    }

    @Test
    fun `doua medicamente la aceeasi ora produc un singur continut cu doua randuri`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza"))
        servicii.salveazaTratament(tratament.copy(id = "tr-2", denumire = "Vitamina D"))
        val id = primaDoza()

        val continut = pregatire.continut(id)!!

        assertThat(continut.dozaIds).hasSize(2)
        assertThat(continut.randuri).hasSize(2)
    }

    @Test
    fun `medicamentele la ore diferite nu se grupeaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza"))
        servicii.salveazaTratament(
            tratament.copy(
                id = "tr-2",
                denumire = "Altceva",
                program = Program.Programat(listOf(LocalTime.of(19, 0)), TiparZile.ZILNIC),
            )
        )
        val id = primaDoza()

        assertThat(pregatire.continut(id)!!.dozaIds).hasSize(1)
    }

    @Test
    fun `eticheta de masa apare in rand cand exista`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(relatieMasa = RelatieMasa.DUPA_MASA))
        val id = primaDoza()

        assertThat(pregatire.continut(id)!!.randuri.single().text).contains("După masă")
    }

    @Test
    fun `o doza inexistenta nu produce continut`() = runTest {
        assertThat(pregatire.continut("inexistent")).isNull()
    }

    @Test
    fun `durata implicita de sunare este cinci minute`() {
        val setari = SetariAlarme(ApplicationProvider.getApplicationContext())
        assertThat(setari.durataSunareMinute).isEqualTo(5)
    }
}
