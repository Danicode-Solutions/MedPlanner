package com.medplanner.ui

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.alarm.SetariAlarme
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.RegeneratorDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.domain.dozare.RezultatGarda
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ReguliDispatcherPrincipal
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import com.medplanner.ui.azi.ModelAzi
import com.medplanner.ui.azi.RezultatConfirmare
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
class ModelAziTest {

    @get:Rule val dispatcherPrincipal = ReguliDispatcherPrincipal()

    private lateinit var db: MedPlannerDatabase
    private lateinit var servicii: ServiciiDoze
    private lateinit var doze: DozaRepository
    private lateinit var tratamente: TratamentRepository
    private lateinit var persoane: PersoanaRepository
    private lateinit var programator: ProgramatorFals
    private lateinit var context: Context

    /** Marti, 1 septembrie 2026, ora 06:00 — inainte de prima doza. */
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
        context = ApplicationProvider.getApplicationContext()
        // Executori sincroni: altfel invalidarea Room ajunge dupa aserttiune si
        // Flow-urile par ca nu reactioneaza la scrieri.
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

    /**
     * Modelul citeste ceasul la construire, deci se creeaza DUPA ce datele exista
     * si dupa ce timpul a avansat.
     */
    private fun creeazaModel() =
        ModelAzi(doze, tratamente, persoane, servicii, ceas, SetariAlarme(context))

    /** Tratamentul se creeaza la 06:00, apoi timpul trece la 12:00. */
    private suspend fun pregatesteDate() {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament)
        ceas.avanseaza(6 * 3600)
    }

    @Test
    fun `fara date starea e goala, nu nula`() = runTest {
        val stare = creeazaModel().stare.value
        assertThat(stare.restante).isEmpty()
        assertThat(stare.aziDupaOra).isEmpty()
    }

    @Test
    fun `cronologia zilei grupeaza dozele pe ora`() = runTest {
        pregatesteDate()

        val stare = creeazaModel().stare.value
        assertThat(stare.aziDupaOra.map { it.first })
            .containsExactly(LocalTime.of(8, 0), LocalTime.of(14, 0), LocalTime.of(20, 0))
            .inOrder()
    }

    @Test
    fun `progresul din antet urmareste confirmarile zilei`() = runTest {
        pregatesteDate()
        val model = creeazaModel()
        assertThat(model.stare.value.progres.total).isEqualTo(3)
        assertThat(model.stare.value.progres.luate).isEqualTo(0)

        servicii.confirma(model.stare.value.restante.single().doza.id)

        assertThat(model.stare.value.progres.luate).isEqualTo(1)
    }

    @Test
    fun `randurile poarta numele persoanei si al medicamentului`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(denumire = "Nolpaza", doza = "1 pastila"))

        val rand = creeazaModel().stare.value.aziDupaOra.first().second.first()
        assertThat(rand.numePersoana).isEqualTo("Maria")
        assertThat(rand.denumire).isEqualTo("Nolpaza")
        assertThat(rand.dozaText).isEqualTo("1 pastila")
    }

    @Test
    fun `marcarea ca sarite atinge doar dozele din dialog, nu cele devenite restante intre timp`() = runTest {
        pregatesteDate() // 12:00: restanta de la 08:00
        val model = creeazaModel()
        val dinDialog = model.stare.value.restante.map { it.doza.id }

        ceas.avanseaza(2 * 3600 + 60) // 14:01: si doza de la 14:00 e acum restanta
        model.reciteste()
        assertThat(model.stare.value.restante).hasSize(2)

        model.marcheazaToateSarite(dinDialog)

        assertThat(model.stare.value.restante.map { it.doza.programatLocal.toLocalTime() })
            .containsExactly(LocalTime.of(14, 0))
    }

    @Test
    fun `o doza confirmata cat timp dialogul e deschis nu devine sarita`() = runTest {
        pregatesteDate() // 12:00: restanta de la 08:00
        val model = creeazaModel()
        val dinDialog = model.stare.value.restante.map { it.doza.id }

        // Intre deschiderea dialogului si „Confirma": „Am luat" de pe alarma
        // unei doze amanate, sau bifarea venita de pe alt telefon.
        servicii.confirma(dinDialog.single())

        model.marcheazaToateSarite(dinDialog)

        assertThat(model.stare.value.progres.luate).isEqualTo(1)
    }

    @Test
    fun `doza de la 08 apare ca restanta la ora 12`() = runTest {
        pregatesteDate()

        val restante = creeazaModel().stare.value.restante
        assertThat(restante).hasSize(1)
        assertThat(restante.single().doza.programatLocal.toLocalTime()).isEqualTo(LocalTime.of(8, 0))
    }

    @Test
    fun `dupa miezul noptii modelul trece la ziua noua cand e recitit`() = runTest {
        pregatesteDate() // 12:00, 1 septembrie
        val model = creeazaModel()
        assertThat(model.stare.value.restante.map { it.doza.programatLocal.toLocalTime() })
            .containsExactly(LocalTime.of(8, 0))

        // Ecranul ramas deschis peste noapte; a doua zi la pranz revine in fata.
        ceas.avanseaza(24 * 3600)
        model.reciteste()

        val stare = model.stare.value
        // Dozele de ieri nu mai stau in lista zilei, ca „urmeaza"...
        assertThat(stare.aziDupaOra.flatMap { it.second }.map { it.doza.programatLocal.toLocalDate() })
            .doesNotContain(LocalDate.of(2026, 9, 1))
        // ...ci sus, la restante — si cele de la 14:00 si 20:00, care ieri la
        // pranz inca nu venisera.
        assertThat(stare.restante.map { it.doza.programatLocal }).containsAtLeast(
            LocalDateTime.of(2026, 9, 1, 14, 0),
            LocalDateTime.of(2026, 9, 1, 20, 0),
        )
    }

    @Test
    fun `o doza confirmata dispare din restante fara reincarcare manuala`() = runTest {
        pregatesteDate()
        val model = creeazaModel()
        val restanta = model.stare.value.restante.single().doza.id

        servicii.confirma(restanta)

        assertThat(model.stare.value.restante).isEmpty()
    }

    @Test
    fun `dozele unei persoane sterse nu apar pe ecran`() = runTest {
        pregatesteDate()
        val model = creeazaModel()
        assertThat(model.stare.value.aziDupaOra).isNotEmpty()

        persoane.sterge("pers-1")

        assertThat(model.stare.value.aziDupaOra).isEmpty()
        assertThat(model.stare.value.restante).isEmpty()
    }

    @Test
    fun `filtrul pe persoana restrange si cronologia si restantele`() = runTest {
        pregatesteDate()
        persoane.salveaza(persoana(id = "pers-2", nume = "Ion"))
        val model = creeazaModel()

        model.filtreazaPersoana("pers-2")
        assertThat(model.stare.value.aziDupaOra).isEmpty()
        assertThat(model.stare.value.restante).isEmpty()

        model.filtreazaPersoana(null)
        assertThat(model.stare.value.aziDupaOra).isNotEmpty()
    }

    @Test
    fun `tratamentele la nevoie apar separat, nu in cronologie`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratament.copy(
                id = "tr-nevoie",
                denumire = "Antialgic",
                program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 4),
            )
        )

        val stare = creeazaModel().stare.value
        assertThat(stare.laNevoie.map { it.tratament.denumire }).containsExactly("Antialgic")
        assertThat(stare.aziDupaOra).isEmpty()
    }

    @Test
    fun `confirmarea retroactiva pastreaza momentul ales, nu momentul apasarii`() = runTest {
        pregatesteDate() // acum e 12:00, restanta e cea de la 08:00
        val model = creeazaModel()
        val doza = model.stare.value.restante.single().doza
        val restanta = doza.id

        val rezultat = model.confirmaLaOra(restanta, doza.programatLocal, LocalTime.of(8, 15))

        assertThat(rezultat).isEqualTo(RezultatConfirmare.Reusit)
        val asteptat = LocalDateTime.of(2026, 9, 1, 8, 15).atZone(ZONA_RO).toInstant()
        assertThat(db.dozaDao().dupaId(restanta)?.confirmatLa).isEqualTo(asteptat.toEpochMilli())
    }

    @Test
    fun `o ora de confirmare din viitor este respinsa`() = runTest {
        pregatesteDate()
        val model = creeazaModel()
        val doza = model.stare.value.restante.single().doza
        val restanta = doza.id

        val rezultat = model.confirmaLaOra(restanta, doza.programatLocal, LocalTime.of(23, 0))

        assertThat(rezultat).isEqualTo(RezultatConfirmare.OraInViitor)
        assertThat(db.dozaDao().dupaId(restanta)?.confirmatLa).isNull()
    }

    /** A doua zi la pranz; restanta de ieri de la 20:00. */
    private fun dozaDeIeriSeara(model: ModelAzi) =
        model.stare.value.restante.single { it.doza.programatLocal == LocalDateTime.of(2026, 9, 1, 20, 0) }.doza

    @Test
    fun `ora aleasa pentru o doza de ieri cade pe ziua de ieri`() = runTest {
        pregatesteDate()
        ceas.avanseaza(24 * 3600) // 12:00, 2 septembrie
        val model = creeazaModel()
        val doza = dozaDeIeriSeara(model)

        // Inainte, ora se punea pe ziua de AZI: 21:30 de azi e in viitor, deci
        // refuz — iar o ora mai devreme s-ar fi scris pe ziua gresita.
        val rezultat = model.confirmaLaOra(doza.id, doza.programatLocal, LocalTime.of(21, 30))

        assertThat(rezultat).isEqualTo(RezultatConfirmare.Reusit)
        val asteptat = LocalDateTime.of(2026, 9, 1, 21, 30).atZone(ZONA_RO).toInstant()
        assertThat(db.dozaDao().dupaId(doza.id)?.confirmatLa).isEqualTo(asteptat.toEpochMilli())
    }

    @Test
    fun `doza de seara luata dupa miezul noptii se scrie pe ziua urmatoare`() = runTest {
        pregatesteDate()
        ceas.avanseaza(24 * 3600) // 12:00, 2 septembrie
        val model = creeazaModel()
        val doza = dozaDeIeriSeara(model)

        val rezultat = model.confirmaLaOra(doza.id, doza.programatLocal, LocalTime.of(0, 30))

        assertThat(rezultat).isEqualTo(RezultatConfirmare.Reusit)
        val asteptat = LocalDateTime.of(2026, 9, 2, 0, 30).atZone(ZONA_RO).toInstant()
        assertThat(db.dozaDao().dupaId(doza.id)?.confirmatLa).isEqualTo(asteptat.toEpochMilli())
    }

    @Test
    fun `confirmarea scade stocul si lasa urma in registru`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(stocCurent = 10.0, unitatePeDoza = 1.0))
        ceas.avanseaza(6 * 3600)
        val model = creeazaModel()

        model.confirma(model.stare.value.restante.single().doza.id)

        assertThat(db.miscareStocDao().soldul(tratament.id)).isEqualTo(-1.0)
        assertThat(db.tratamentDao().dupaId(tratament.id)?.stocCurent).isEqualTo(9.0)
    }

    @Test
    fun `o doza reconfirmata nu consuma a doua oara din cutie`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(tratament.copy(stocCurent = 10.0, unitatePeDoza = 1.0))
        ceas.avanseaza(6 * 3600)
        val model = creeazaModel()
        val id = model.stare.value.restante.single().doza.id

        servicii.confirma(id)
        servicii.confirma(id)

        assertThat(db.miscareStocDao().soldul(tratament.id)).isEqualTo(-1.0)
    }

    @Test
    fun `un tratament fara stoc urmarit nu produce miscari`() = runTest {
        pregatesteDate() // stocCurent = null
        val model = creeazaModel()

        model.confirma(model.stare.value.restante.single().doza.id)

        assertThat(db.miscareStocDao().soldul(tratament.id)).isEqualTo(0.0)
    }

    private val laNevoie = tratament.copy(
        id = "tr-nevoie",
        denumire = "Antialgic",
        program = Program.LaNevoie(intervalMinimMinute = 240, maximZilnic = 2),
    )

    @Test
    fun `o luare la nevoie nu intra in progresul zilei`() = runTest {
        pregatesteDate()
        servicii.salveazaTratament(laNevoie)
        servicii.inregistreazaLaNevoie(laNevoie.id)

        val progres = creeazaModel().stare.value.progres
        // Doar cele trei doze programate; luarea la nevoie nu umfla totalul.
        assertThat(progres.total).isEqualTo(3)
        assertThat(progres.luate).isEqualTo(0)
    }

    @Test
    fun `am luat acum creeaza o doza deja confirmata`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie)

        servicii.inregistreazaLaNevoie(laNevoie.id)

        val doze = db.dozaDao().aleTratamentului(laNevoie.id)
        assertThat(doze).hasSize(1)
        assertThat(doze.single().stare).isEqualTo(StareDoza.LUATA)
        assertThat(doze.single().confirmatLa).isEqualTo(ceas.acum().toEpochMilli())
    }

    @Test
    fun `garda avertizeaza dar nu blocheaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie)

        servicii.inregistreazaLaNevoie(laNevoie.id)
        // Un minut mai tarziu — cu mult sub intervalul minim de patru ore.
        // Ceasul avanseaza pentru ca indexul unic (tratamentId, programatLa) nu
        // accepta doua doze in aceeasi milisecunda; pe un ecran real, doua
        // atingeri nu cad niciodata la aceeasi milisecunda.
        ceas.avanseaza(60)
        val rezultat = servicii.inregistreazaLaNevoie(laNevoie.id)

        assertThat(rezultat).isInstanceOf(RezultatGarda.PreaDevreme::class.java)
        // Doza EXISTA: aplicatia nu stie mai bine decat omul care are durere.
        assertThat(db.dozaDao().aleTratamentului(laNevoie.id)).hasSize(2)
    }

    @Test
    fun `nici maximul zilnic atins nu blocheaza`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie) // maximZilnic = 2

        servicii.inregistreazaLaNevoie(laNevoie.id)
        ceas.avanseaza(60)
        servicii.inregistreazaLaNevoie(laNevoie.id)
        ceas.avanseaza(60)
        val rezultat = servicii.inregistreazaLaNevoie(laNevoie.id)

        assertThat(rezultat).isInstanceOf(RezultatGarda.MaximAtins::class.java)
        assertThat(db.dozaDao().aleTratamentului(laNevoie.id)).hasSize(3)
    }

    @Test
    fun `dozele la nevoie nu produc alarme`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie)

        servicii.inregistreazaLaNevoie(laNevoie.id)

        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `o doza la nevoie scade stocul ca oricare alta`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie.copy(stocCurent = 20.0, unitatePeDoza = 2.0))

        servicii.inregistreazaLaNevoie(laNevoie.id)

        assertThat(db.miscareStocDao().soldul(laNevoie.id)).isEqualTo(-2.0)
        assertThat(db.tratamentDao().dupaId(laNevoie.id)?.stocCurent).isEqualTo(18.0)
    }

    @Test
    fun `ViewModel-ul publica avertismentul doar cand exista`() = runTest {
        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(laNevoie)
        val model = creeazaModel()

        model.amLuatAcum(laNevoie.id)
        assertThat(model.avertismentLaNevoie.value).isNull()

        ceas.avanseaza(60)
        model.amLuatAcum(laNevoie.id)
        assertThat(model.avertismentLaNevoie.value).isInstanceOf(RezultatGarda.PreaDevreme::class.java)
    }

    @Test
    fun `confirmarea prin ViewModel re-armeaza alarma`() = runTest {
        pregatesteDate()
        val model = creeazaModel()
        val armariInainte = programator.armari.size

        model.confirma(model.stare.value.restante.single().doza.id)

        // Interfata nu are voie sa ocoleasca motorul: orice scriere re-armeaza.
        assertThat(programator.armari.size).isGreaterThan(armariInainte)
    }
}
