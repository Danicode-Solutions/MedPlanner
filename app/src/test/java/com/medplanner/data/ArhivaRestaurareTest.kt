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
import com.medplanner.data.backup.RezultatRestaurare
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
import kotlinx.coroutines.flow.first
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
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class ArhivaRestaurareTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var servicii: ServiciiDoze
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals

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

        programator = ProgramatorFals()
        val doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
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

    private suspend fun arhiveaza(): ByteArray =
        ByteArrayOutputStream().also { arhiva.scrie(it) }.toByteArray()

    @Test
    fun `restaurarea aduce inapoi persoanele si tratamentele`() = runTest {
        val octeti = arhiveaza()
        servicii.stergeTratament("tr-1")
        persoane.sterge("pers-1")

        val rezultat = arhiva.restaureaza(octeti.inputStream())

        assertThat(rezultat).isInstanceOf(RezultatRestaurare.Reusit::class.java)
        assertThat(db.persoanaDao().dupaId("pers-1")?.nume).isEqualTo("Maria")
        assertThat(db.tratamentDao().dupaId("tr-1")).isNotNull()
    }

    @Test
    fun `restaurarea inlocuieste, nu fuzioneaza`() = runTest {
        val octeti = arhiveaza()
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))

        arhiva.restaureaza(octeti.inputStream())

        // Fuziunea a doua baze fara sincronizare reala produce dubluri si doze
        // fantoma. Ce nu era in arhiva dispare — cu avertisment in interfata.
        assertThat(db.persoanaDao().toate().first().map { it.nume }).containsExactly("Maria")
    }

    @Test
    fun `restaurarea re-armeaza alarma`() = runTest {
        val octeti = arhiveaza()
        db.dozaDao().stergeTot()
        programator.simuleazaPierdere()

        arhiva.restaureaza(octeti.inputStream())

        // Invariantul din 1B: exact o alarma armata, corespunzand primei doze
        // scadente. O restaurare care lasa alarma pe o doza inexistenta il rupe.
        val armata = programator.armata()
        assertThat(armata).isNotNull()
        val prima = db.dozaDao().urmatoareaScadenta(ceas.acum().toEpochMilli())
        assertThat(armata!!.dozaId).isEqualTo(prima!!.id)
    }

    @Test
    fun `un fisier scris de o versiune mai noua se refuza`() = runTest {
        val rezultat = arhiva.restaureaza(arhivaCuVersiune(99).inputStream())

        assertThat(rezultat).isEqualTo(RezultatRestaurare.PreaNou(99))
    }

    @Test
    fun `un fisier care nu e arhiva se refuza fara sa strice baza`() = runTest {
        val rezultat = arhiva.restaureaza("nu sunt un zip".toByteArray().inputStream())

        assertThat(rezultat).isEqualTo(RezultatRestaurare.Nevalid)
        assertThat(db.persoanaDao().dupaId("pers-1")).isNotNull()
    }

    @Test
    fun `o arhiva fara date-json se refuza`() = runTest {
        val goala = ByteArrayOutputStream().also { iesire ->
            ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(ZipEntry("altceva.txt"))
                zip.write("nimic".toByteArray())
                zip.closeEntry()
            }
        }.toByteArray()

        assertThat(arhiva.restaureaza(goala.inputStream())).isEqualTo(RezultatRestaurare.Nevalid)
    }

    /** Arhiva cu o versiune de schema aleasa, construita direct. */
    private fun arhivaCuVersiune(versiune: Int): ByteArray {
        val json = """{"versiuneSchema":$versiune,"creatLa":0,"persoane":[],""" +
            """"tratamente":[],"doze":[],"miscariStoc":[]}"""
        return ByteArrayOutputStream().also { iesire ->
            ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(ZipEntry("date.json"))
                zip.write(json.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }.toByteArray()
    }
}
