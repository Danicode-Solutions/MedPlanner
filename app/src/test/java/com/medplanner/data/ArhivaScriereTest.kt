package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.FormatBackup
import com.medplanner.data.backup.RezultatCitire
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.poze.StocarePoze
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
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
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
class ArhivaScriereTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var servicii: ServiciiDoze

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
        val persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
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
            tratamentProgramat(
                ore = listOf(LocalTime.of(8, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
                stocCurent = 20.0,
            )
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scrieArhiva(): ByteArray =
        ByteArrayOutputStream().also { arhiva.scrie(it) }.toByteArray()

    private fun intrariDin(octeti: ByteArray): List<String> {
        val nume = mutableListOf<String>()
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                nume += intrare.name
                intrare = zip.nextEntry
            }
        }
        return nume
    }

    private fun jsonDin(octeti: ByteArray): String {
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                if (intrare.name == FormatBackup.NUME_JSON) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                intrare = zip.nextEntry
            }
        }
        error("arhiva nu contine ${FormatBackup.NUME_JSON}")
    }

    @Test
    fun `arhiva contine datele si folderul de poze`() = runTest {
        val nume = intrariDin(scrieArhiva())

        assertThat(nume).containsAtLeast(FormatBackup.NUME_JSON, FormatBackup.FOLDER_POZE)
    }

    @Test
    fun `arhiva contine persoanele, tratamentele si dozele`() = runTest {
        val rezultat = FormatBackup.decodeaza(jsonDin(scrieArhiva()))

        assertThat(rezultat).isInstanceOf(RezultatCitire.Bun::class.java)
        val continut = (rezultat as RezultatCitire.Bun).continut
        assertThat(continut.persoane.map { it.nume }).containsExactly("Maria")
        assertThat(continut.tratamente).hasSize(1)
        assertThat(continut.doze).isNotEmpty()
    }

    @Test
    fun `arhiva contine si miscarile de stoc`() = runTest {
        ceas.avanseaza(3 * 3600)
        servicii.confirma(db.dozaDao().aleTratamentului("tr-1").first().id)

        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        // Registrul explica de ce soldul e ce e. Fara el, un stoc restaurat ar
        // fi un numar fara istorie.
        assertThat(continut.miscariStoc).hasSize(1)
    }

    @Test
    fun `randurile sterse logic raman in arhiva`() = runTest {
        servicii.stergeTratament("tr-1")

        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        // `sters = 1` e stare, nu absenta. Un backup trebuie sa refaca starea exacta.
        assertThat(continut.tratamente.single().sters).isTrue()
    }

    @Test
    fun `arhiva poarta momentul crearii, luat de la Ceas`() = runTest {
        val continut = (FormatBackup.decodeaza(jsonDin(scrieArhiva())) as RezultatCitire.Bun).continut

        assertThat(continut.creatLa).isEqualTo(start.toEpochMilli())
    }
}
