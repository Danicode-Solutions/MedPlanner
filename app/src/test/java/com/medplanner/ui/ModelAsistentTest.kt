package com.medplanner.ui

import android.content.Context
import java.io.File
import android.graphics.Bitmap
import android.net.Uri
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import java.io.ByteArrayOutputStream
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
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
import com.medplanner.ui.tratament.AlegereProgram
import com.medplanner.ui.tratament.ModelAsistent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ModelAsistentTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var tratamente: TratamentRepository
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals
    private lateinit var stocare: StocarePoze
    private lateinit var context: Context

    /** Marti, 1 septembrie 2026, ora 12:00. */
    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext<Context>()
        // Dispecerul de test, nu Dispatchers.IO: altfel salvarea pozei sare pe
        // alt fir si aserzarile de dupa `puneImagine` ar citi starea inainte ca
        // ea sa se schimbe.
        stocare = StocarePoze(context, UnconfinedTestDispatcher())
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        programator = ProgramatorFals()
        doze = dozaRepository(db, ceas)
        tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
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
    }

    @After
    fun inchide() = db.close()

    private fun creeazaModel(argumente: Map<String, Any?> = emptyMap()) = ModelAsistent(
        tratamente = tratamente,
        persoaneRepo = persoane,
        doze = doze,
        servicii = servicii,
        ceas = ceas,
        identitate = identitate,
        stocare = stocare,
        context = context,
        stareSalvata = SavedStateHandle(argumente),
    )

    private fun ModelAsistent.completeazaValid() = actualizeaza {
        it.copy(persoanaId = "pers-1", denumire = "Nolpaza", doza = "1 pastilă")
    }

    @Test
    fun `previzualizarea arata exact urmatoarele cinci doze`() = runTest {
        val model = creeazaModel()
        model.completeazaValid()
        model.actualizeaza {
            it.copy(
                alegereProgram = AlegereProgram.INTERVAL,
                oraAncora = LocalTime.of(6, 0),
                intervalOre = 8,
            )
        }

        val doze = model.previzualizare()

        assertThat(doze).hasSize(5)
        assertThat(doze.map { it.local.toLocalTime() }).containsExactly(
            LocalTime.of(14, 0), LocalTime.of(22, 0),
            LocalTime.of(6, 0), LocalTime.of(14, 0), LocalTime.of(22, 0),
        ).inOrder()
    }

    @Test
    fun `previzualizarea nu scrie nimic in baza`() = runTest {
        val model = creeazaModel()
        model.completeazaValid()

        model.previzualizare()

        assertThat(db.dozaDao().numarTotalInclusivSterse()).isEqualTo(0)
        assertThat(db.tratamentDao().toateActive()).isEmpty()
    }

    @Test
    fun `previzualizarea expune orele de noapte`() = runTest {
        val model = creeazaModel()
        model.completeazaValid()
        model.actualizeaza {
            it.copy(
                alegereProgram = AlegereProgram.INTERVAL,
                oraAncora = LocalTime.of(8, 0),
                intervalOre = 5,
            )
        }

        val ore = model.previzualizare().map { it.local.toLocalTime() }

        // Exact greseala pe care pasul 5 exista sa o prinda: „la fiecare 5 ore
        // de la 08:00" inseamna si 23:00, apoi 4 dimineata.
        assertThat(ore).contains(LocalTime.of(23, 0))
        assertThat(ore).contains(LocalTime.of(4, 0))
    }

    @Test
    fun `previzualizarea e goala pentru un tratament la nevoie`() = runTest {
        val model = creeazaModel()
        model.completeazaValid()
        model.actualizeaza { it.copy(alegereProgram = AlegereProgram.LA_NEVOIE) }

        assertThat(model.previzualizare()).isEmpty()
    }

    @Test
    fun `previzualizarea e goala cat timp starea e invalida`() = runTest {
        val model = creeazaModel()
        // Fara persoana si fara denumire.
        assertThat(model.previzualizare()).isEmpty()
    }

    @Test
    fun `salvarea trece prin ServiciiDoze si armeaza alarma`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()
        model.completeazaValid()
        model.actualizeaza { it.copy(ore = listOf(LocalTime.of(20, 0))) }

        var gata = false
        model.salveaza { gata = true }

        assertThat(gata).isTrue()
        assertThat(db.tratamentDao().toateActive()).hasSize(1)
        assertThat(programator.armata()).isNotNull()
    }

    @Test
    fun `o stare invalida nu salveaza nimic`() = runTest {
        val model = creeazaModel()
        var gata = false

        model.salveaza { gata = true }

        assertThat(gata).isFalse()
        assertThat(db.tratamentDao().toateActive()).isEmpty()
    }

    @Test
    fun `persoana precompletata din fisa ajunge in stare`() = runTest {
        val model = creeazaModel(mapOf("persoanaId" to "pers-7"))
        assertThat(model.stare.value.persoanaId).isEqualTo("pers-7")
    }

    @Test
    fun `la editare starea se incarca din tratamentul existent`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            com.medplanner.fixturi.tratamentInterval(
                oraAncora = LocalTime.of(7, 0),
                intervalOre = 6,
                dataStart = java.time.LocalDate.of(2026, 9, 1),
            ).copy(denumire = "Augmentin", doza = "1 comprimat")
        )

        val model = creeazaModel(mapOf("id" to "tr-1"))

        assertThat(model.stare.value.idExistent).isEqualTo("tr-1")
        assertThat(model.stare.value.denumire).isEqualTo("Augmentin")
        assertThat(model.stare.value.alegereProgram).isEqualTo(AlegereProgram.INTERVAL)
        assertThat(model.stare.value.intervalOre).isEqualTo(6)
    }

    @Test
    fun `asistentul nou nu are modificari pana nu se atinge ceva`() = runTest {
        val model = creeazaModel()
        assertThat(model.areModificari.value).isFalse()

        model.actualizeaza { it.copy(denumire = "Nolpaza") }

        assertThat(model.areModificari.value).isTrue()
    }

    @Test
    fun `la editare nu apar modificari dupa incarcare, doar dupa o schimbare`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            com.medplanner.fixturi.tratamentInterval(
                oraAncora = LocalTime.of(7, 0),
                intervalOre = 6,
                dataStart = java.time.LocalDate.of(2026, 9, 1),
            )
        )

        val model = creeazaModel(mapOf("id" to "tr-1"))
        assertThat(model.stare.value.idExistent).isEqualTo("tr-1")
        assertThat(model.areModificari.value).isFalse()

        model.actualizeaza { it.copy(relatieMasa = com.medplanner.domain.model.RelatieMasa.DUPA_MASA) }

        assertThat(model.areModificari.value).isTrue()
    }

    @Test
    fun `tratament disparut la editare, ce scrie omul dupa aceea e modificare`() = runTest {
        // Id inexistent: nu se incarca nimic, dar asistentul ramane folosibil.
        val model = creeazaModel(mapOf("id" to "nu-exista"))
        assertThat(model.areModificari.value).isFalse()

        model.actualizeaza { it.copy(denumire = "Nolpaza") }

        assertThat(model.areModificari.value).isTrue()
    }

    @Test
    fun `la editarea unui tratament cu istoric se semnaleaza avertismentul`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            com.medplanner.fixturi.tratamentProgramat(
                ore = listOf(LocalTime.of(14, 0)),
                dataStart = java.time.LocalDate.of(2026, 9, 1),
            )
        )
        ceas.avanseaza(3 * 3600)
        servicii.confirma(db.dozaDao().aleTratamentului("tr-1").first().id)

        val model = creeazaModel(mapOf("id" to "tr-1"))

        assertThat(model.areIstoric.value).isTrue()
    }

    @Test
    fun `problemele de validare se publica pe masura ce starea se schimba`() = runTest {
        val model = creeazaModel()
        assertThat(model.probleme.value).isNotEmpty()

        model.completeazaValid()

        assertThat(model.probleme.value).isEmpty()
    }

    @Test
    fun `un uri necitibil nu darama asistentul, ci semnaleaza o eroare`() = runTest {
        val model = creeazaModel()

        // Un fisier care nu exista: openInputStream arunca FileNotFoundException
        // sincron, inainte de orice decodare — exact cazul unei poze alese din
        // galerie si stearsa intre timp.
        //
        // Cazul inrudit — un fisier citibil care nu e imagine — nu se poate
        // testa aici: ShadowBitmapFactory din Robolectric intoarce un bitmap
        // orice ar primi. Sta in matricea manuala, proba F6.
        model.puneImagine(Uri.fromFile(File(context.cacheDir, "nu-exista.jpg")))

        assertThat(model.stare.value.pozaCale).isNull()
        assertThat(model.eroarePoza.value).isNotNull()
    }

    @Test
    fun `eroarea de poza dispare dupa ce a fost vazuta`() = runTest {
        val model = creeazaModel()
        model.puneImagine(Uri.fromFile(File(context.cacheDir, "nu-exista.jpg")))
        assertThat(model.eroarePoza.value).isNotNull()

        model.eroarePozaVazuta()

        assertThat(model.eroarePoza.value).isNull()
    }

    @Test
    fun `o poza citibila ajunge in starea asistentului`() = runTest {
        val model = creeazaModel()
        val sursa = File(context.cacheDir, "aleasa.jpg").apply {
            writeBytes(
                ByteArrayOutputStream().also {
                    Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
                        .compress(Bitmap.CompressFormat.JPEG, 90, it)
                }.toByteArray()
            )
        }

        model.puneImagine(Uri.fromFile(sursa))

        // Calea reusita a functionalitatii. Fara testul asta, linia care pune
        // `pozaCale` in stare se putea sterge fara ca nimic sa se faca rosu —
        // adica nimeni n-ar mai fi putut atasa vreo poza, vreodata.
        val cale = model.stare.value.pozaCale
        assertThat(cale).isNotNull()
        assertThat(stocare.exista(cale!!)).isTrue()
        assertThat(model.eroarePoza.value).isNull()
    }

    @Test
    fun `o poza reusita sterge eroarea ramasa de la incercarea dinainte`() = runTest {
        val model = creeazaModel()
        model.puneImagine(Uri.fromFile(File(context.cacheDir, "nu-exista.jpg")))
        assertThat(model.eroarePoza.value).isNotNull()

        val sursa = File(context.cacheDir, "buna.jpg").apply {
            writeBytes(
                ByteArrayOutputStream().also {
                    Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
                        .compress(Bitmap.CompressFormat.JPEG, 90, it)
                }.toByteArray()
            )
        }
        model.puneImagine(Uri.fromFile(sursa))

        // Altfel mesajul de eroare ar ramane lipit peste o alegere reusita.
        assertThat(model.eroarePoza.value).isNull()
    }

    @Test
    fun `stergerea pozei scoate calea din stare, fara sa atinga fisierul`() = runTest {
        val model = creeazaModel()
        val cale = stocare.salveaza(
            ByteArrayOutputStream().also {
                Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
                    .compress(Bitmap.CompressFormat.JPEG, 90, it)
            }.toByteArray().inputStream()
        )!!
        model.actualizeaza { it.copy(pozaCale = cale) }

        model.stergePoza()

        assertThat(model.stare.value.pozaCale).isNull()
        // Jumatatea din titlu care conteaza: daca utilizatorul renunta la
        // asistent fara sa salveze, poza originala trebuie sa fie inca acolo.
        assertThat(stocare.exista(cale)).isTrue()
    }
}
