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
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dispozitiv
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.persoane.ModelFisa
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
class ModelFisaTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var tratamente: TratamentRepository
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    private val tratament = tratamentProgramat(
        ore = listOf(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0)),
        dataStart = LocalDate.of(2026, 9, 1),
    )

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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

    private fun creeazaModel() = ModelFisa(
        persoane = persoane,
        tratamente = tratamente,
        doze = doze,
        dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, identitate),
        servicii = servicii,
        ceas = ceas,
        stareSalvata = SavedStateHandle(mapOf("id" to "pers-1")),
    )

    @Test
    fun `fisa incarca persoana si tratamentele ei`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza"))

        val stare = creeazaModel().stare.value

        assertThat(stare.persoana?.nume).isEqualTo("Maria")
        assertThat(stare.active.map { it.tratament.denumire }).containsExactly("Nolpaza")
    }

    @Test
    fun `oprirea unui tratament ii sterge dozele viitoare`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        val model = creeazaModel()
        assertThat(db.dozaDao().aleTratamentului(tratament.id)).isNotEmpty()

        model.comutaActiv(tratament)

        assertThat(db.dozaDao().aleTratamentului(tratament.id)).isEmpty()
        assertThat(model.stare.value.oprite).hasSize(1)
        assertThat(model.stare.value.active).isEmpty()
    }

    @Test
    fun `stergerea unui tratament nu atinge istoricul confirmat`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 3600) // e 09:00, doza de la 08:00 a trecut
        val deConfirmat = db.dozaDao().aleTratamentului(tratament.id).first().id
        servicii.confirma(deConfirmat)

        servicii.stergeTratament(tratament.id)

        // Randul confirmat exista in continuare in baza, nesters.
        assertThat(db.dozaDao().dupaId(deConfirmat)?.stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `un tratament cu istoric nu se poate sterge, doar opri`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(3 * 3600)
        val prima = db.dozaDao().aleTratamentului(tratament.id).first().id
        servicii.confirma(prima)

        val stare = creeazaModel().stare.value

        // Stergerea ar ascunde si istoricul: interogarile de afisare fac JOIN pe
        // tratamente cu sters = 0.
        assertThat(stare.active.single().poateFiSters).isFalse()
    }

    @Test
    fun `un tratament proaspat, fara istoric, se poate sterge`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)

        val stare = creeazaModel().stare.value

        assertThat(stare.active.single().poateFiSters).isTrue()
    }

    @Test
    fun `aderenta numara doar dozele trecute`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(9 * 3600) // e 15:00: au trecut 08:00 si 14:00
        val trecute = db.dozaDao().aleTratamentului(tratament.id)
            .filter { it.programatLa <= ceas.acum().toEpochMilli() }
        servicii.confirma(trecute.first().id)

        val aderenta = creeazaModel().stare.value.aderenta

        // Una luata din doua trecute. Doza de la 20:00 nu intra — inca nu e ratata.
        assertThat(aderenta).isWithin(0.001).of(0.5)
    }

    @Test
    fun `fisa deschisa inainte de o doza o vede dupa ce se reciteste ceasul`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(92 * 60) // 07:32: fisa se deschide, nicio doza trecuta
        val model = creeazaModel()
        assertThat(model.stare.value.aderenta).isNull()

        ceas.avanseaza(28 * 60) // 08:00: doza se ia (pe Azi, din notificare)
        val prima = db.dozaDao().aleTratamentului(tratament.id).first().id
        servicii.confirma(prima)
        model.reciteste() // revenirea pe ecran sau bataia de minut

        assertThat(model.stare.value.aderenta).isWithin(0.001).of(1.0)
    }

    @Test
    fun `fara nicio doza trecuta aderenta e necunoscuta, nu zero`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)

        // Zero la suta ar arata ca un esec; absenta datelor e altceva.
        assertThat(creeazaModel().stare.value.aderenta).isNull()
    }

    @Test
    fun `data nasterii se salveaza si se citeste inapoi`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()

        model.salveaza(
            model.stare.value.persoana!!.copy(dataNasterii = LocalDate.of(1951, 3, 14))
        )

        assertThat(db.persoanaDao().dupaId("pers-1")?.dataNasterii)
            .isEqualTo(LocalDate.of(1951, 3, 14))
    }

    @Test
    fun `data nasterii poate fi stearsa inapoi la necompletat`() = runTest {
        persoane.salveaza(persoana(nume = "Maria").copy(dataNasterii = LocalDate.of(1951, 3, 14)))
        val model = creeazaModel()

        // Completata din greseala: dialogul are „Sterge data", iar campul e optional.
        model.salveaza(model.stare.value.persoana!!.copy(dataNasterii = null))

        assertThat(db.persoanaDao().dupaId("pers-1")?.dataNasterii).isNull()
    }

    @Test
    fun `proprietarul si escaladarea se salveaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()

        model.salveaza(
            model.stare.value.persoana!!.copy(
                dispozitivProprietarId = "telefonul-mamei",
                escaladareMinute = 45,
            )
        )

        val salvata = db.persoanaDao().dupaId("pers-1")!!
        assertThat(salvata.dispozitivProprietarId).isEqualTo("telefonul-mamei")
        assertThat(salvata.escaladareMinute).isEqualTo(45)
    }

    @Test
    fun `fisa ofera dispozitivele din gospodarie ca alegeri`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        db.dispozitivDao().insereaza(dispozitiv("telefonul-fiului", nume = "Telefonul fiului"))
        db.dispozitivDao().insereaza(dispozitiv("telefonul-mamei", nume = "Telefonul mamei"))

        val stare = creeazaModel().stare.value

        assertThat(stare.dispozitive.map { it.nume })
            .containsExactly("Telefonul fiului", "Telefonul mamei")
    }

    @Test
    fun `schimbarea proprietarului re-armeaza alarma`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        val model = creeazaModel()
        programator.simuleazaPierdere()

        model.salveaza(model.stare.value.persoana!!.copy(dispozitivProprietarId = "alt-telefon"))

        // Persoana a trecut la alt telefon: dozele ei nu mai sunt ale mele, deci
        // alarma trebuie reevaluata imediat, nu la urmatoarea confirmare.
        assertThat(programator.armari).isNotEmpty()
    }

    @Test
    fun `salvarea fisei recalculeaza initiala din nume`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        val model = creeazaModel()

        model.salveaza(model.stare.value.persoana!!.copy(nume = "Ioana", note = "alergie la penicilină"))

        val salvata = db.persoanaDao().dupaId("pers-1")!!
        assertThat(salvata.nume).isEqualTo("Ioana")
        assertThat(salvata.initiala).isEqualTo("I")
        assertThat(salvata.note).isEqualTo("alergie la penicilină")
    }
}
