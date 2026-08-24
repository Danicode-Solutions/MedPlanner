package com.medplanner.ui

import android.content.Context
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
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.istoric.ModelIstoric
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class ModelIstoricTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository
    private lateinit var persoane: PersoanaRepository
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

        doze = dozaRepository(db, ceas)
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

        persoane.salveaza(persoana(id = "pers-1", nume = "Maria"))
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-1",
                ore = listOf(LocalTime.of(8, 0), LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(9, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            ).copy(persoanaId = "pers-2", denumire = "Concor")
        )
    }

    @After
    fun inchide() = db.close()

    private fun creeazaModel(persoanaId: String? = null) = ModelIstoric(
        doze = doze,
        persoane = persoane,
        tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
        ceas = ceas,
        stareSalvata = SavedStateHandle(
            if (persoanaId == null) emptyMap() else mapOf("persoanaId" to persoanaId)
        ),
    )

    @Test
    fun `istoricul se grupeaza pe zile`() = runTest {
        val model = creeazaModel()

        val zile = model.stare.value.zile

        assertThat(zile).isNotEmpty()
        assertThat(zile.first().first).isEqualTo(LocalDate.of(2026, 9, 1))
    }

    @Test
    fun `argumentul de ruta preselecteaza persoana`() = runTest {
        val model = creeazaModel(persoanaId = "pers-2")

        assertThat(model.stare.value.persoanaFiltrata).isEqualTo("pers-2")
        assertThat(model.stare.value.zile.flatMap { it.second }.map { it.numePersoana }.toSet())
            .containsExactly("Ion")
    }

    @Test
    fun `filtrarea pe persoana schimba si statisticile, nu doar lista`() = runTest {
        ceas.avanseaza(4 * 3600) // e 10:00: au trecut 08:00 (Maria) si 09:00 (Ion)
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id
        servicii.confirma(prima)

        val model = creeazaModel()
        model.filtreazaPersoana("pers-1")

        val statistici = model.stare.value.statistici
        assertThat(statistici.trecute).isEqualTo(1)
        assertThat(statistici.aderenta).isWithin(0.001).of(1.0)
    }

    @Test
    fun `intervalul implicit e de 30 de zile`() = runTest {
        assertThat(creeazaModel().stare.value.zileInapoi).isEqualTo(30)
    }

    @Test
    fun `schimbarea intervalului reinterogheaza`() = runTest {
        val model = creeazaModel()
        model.seteazaInterval(7)

        assertThat(model.stare.value.zileInapoi).isEqualTo(7)
        // Un interval mai scurt nu poate contine mai multe zile decat unul lung.
        assertThat(model.stare.value.zile).isNotEmpty()
    }

    @Test
    fun `randul unei doze luate poarta intarzierea`() = runTest {
        ceas.avanseaza(3 * 3600) // 09:00
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id
        servicii.confirma(prima) // programata la 08:00, confirmata la 09:00

        val rand = creeazaModel().stare.value.zile
            .flatMap { it.second }
            .single { it.dozaId == prima }

        assertThat(rand.stare).isEqualTo(StareDoza.LUATA)
        assertThat(rand.intarziereMinute).isEqualTo(60L)
        assertThat(rand.confirmatLaOra).isEqualTo(LocalTime.of(9, 0))
    }

    @Test
    fun `o doza viitoare e marcata ca netrecuta`() = runTest {
        val randuri = creeazaModel().stare.value.zile.flatMap { it.second }

        // La 06:00, doza de la 20:00 inca n-a fost ratata.
        val seara = randuri.single { it.ora == LocalTime.of(20, 0) && it.zi == LocalDate.of(2026, 9, 1) }
        assertThat(seara.trecuta).isFalse()
    }

    @Test
    fun `istoricul nu arata zile viitoare`() = runTest {
        ceas.avanseaza(4 * 3600) // e 10:00, deci doza de maine de la 08:00 e in 22 de ore

        val zile = creeazaModel().stare.value.zile.map { it.first }

        // O fereastra de „acum plus 24 de ore" ar prinde-o si ar pune o grupa
        // „Maine" intr-un ecran numit Istoric. Limita e sfarsitul zilei curente.
        assertThat(zile).containsExactly(LocalDate.of(2026, 9, 1))
    }

    @Test
    fun `zilele vin cu cea mai recenta prima`() = runTest {
        ceas.avanseaza(30 * 3600) // trecem in ziua urmatoare
        val model = creeazaModel()

        val zile = model.stare.value.zile.map { it.first }

        assertThat(zile).isInOrder(compareByDescending<LocalDate> { it })
    }

    @Test
    fun `construiesteRaport intoarce null fara persoana aleasa`() = runTest {
        // Un raport „pentru toata lumea" n-are sens la medic: fiecare pacient
        // are propria hartie.
        assertThat(creeazaModel().construiesteRaport()).isNull()
    }

    @Test
    fun `construiesteRaport aduna persoana, tratamentele si intrarile deja incarcate`() = runTest {
        val model = creeazaModel(persoanaId = "pers-1")

        val raport = model.construiesteRaport()

        assertThat(raport).isNotNull()
        assertThat(raport!!.antet.numePersoana).isEqualTo("Maria")
        assertThat(raport.tratamente.map { it.denumire }).containsExactly("Test")
    }

    @Test
    fun `construiesteRaport foloseste aceleasi statistici ca ecranul`() = runTest {
        ceas.avanseaza(4 * 3600) // e 10:00: a trecut doza de 08:00
        val prima = db.dozaDao().aleTratamentului("tr-1").first().id
        servicii.confirma(prima)

        val model = creeazaModel(persoanaId = "pers-1")

        val raport = model.construiesteRaport()

        // Doua procente diferite — unul pe ecran, altul pe hartia dusa la
        // medic — ar fi mai rau decat niciun raport.
        assertThat(raport!!.statistici).isEqualTo(model.stare.value.statistici)
    }
}
