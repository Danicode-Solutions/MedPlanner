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
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.poze.StocarePoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.setari.ModelBackup
import com.medplanner.ui.setari.StareBackup
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class ModelBackupTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var persoane: PersoanaRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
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

        val doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        val servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        arhiva = ArhivaBackup(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            servicii = servicii,
            ceas = ceas,
            poze = StocarePoze(context),
        )

        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `modelul porneste inactiv`() = runTest {
        assertThat(ModelBackup(arhiva).stare.value).isEqualTo(StareBackup.Inactiv)
    }

    @Test
    fun `exportul reuseste si spune asta`() = runTest {
        val model = ModelBackup(arhiva)
        val iesire = ByteArrayOutputStream()

        model.exporta(iesire).join()

        assertThat(iesire.toByteArray()).isNotEmpty()
        assertThat(model.stare.value).isInstanceOf(StareBackup.Gata::class.java)
    }

    @Test
    fun `restaurarea raporteaza cate randuri a adus`() = runTest {
        val model = ModelBackup(arhiva)
        val iesire = ByteArrayOutputStream()
        model.exporta(iesire).join()

        model.restaureaza(iesire.toByteArray().inputStream()).join()

        val stare = model.stare.value
        assertThat(stare).isInstanceOf(StareBackup.Gata::class.java)
        assertThat((stare as StareBackup.Gata).mesaj).contains("1 persoană")
    }

    @Test
    fun `un fisier nevalid produce un mesaj de esec, nu o exceptie`() = runTest {
        val model = ModelBackup(arhiva)

        model.restaureaza("nu sunt un zip".toByteArray().inputStream()).join()

        val stare = model.stare.value
        assertThat(stare).isInstanceOf(StareBackup.Esuat::class.java)
        assertThat((stare as StareBackup.Esuat).mesaj).contains("nu e o arhivă MedPlanner")
    }

    @Test
    fun `un fisier scris de o versiune mai noua spune ce sa faca utilizatorul`() = runTest {
        val model = ModelBackup(arhiva)
        val json = """{"versiuneSchema":99,"creatLa":0,"persoane":[],""" +
            """"tratamente":[],"doze":[],"miscariStoc":[]}"""
        val octeti = ByteArrayOutputStream().also { iesire ->
            ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(ZipEntry("date.json"))
                zip.write(json.toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()

        model.restaureaza(octeti.inputStream()).join()

        // „Eroare" n-ar ajuta pe nimeni. Utilizatorul trebuie sa stie ca fisierul
        // e bun si aplicatia e veche.
        assertThat((model.stare.value as StareBackup.Esuat).mesaj).contains("Actualizează")
    }

    @Test
    fun `mesajul se poate inchide`() = runTest {
        val model = ModelBackup(arhiva)
        model.exporta(ByteArrayOutputStream()).join()

        model.inchideMesajul()

        assertThat(model.stare.value).isEqualTo(StareBackup.Inactiv)
    }
}
