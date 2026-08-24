package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DispozitivRepository
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.data.sincronizare.Sincronizator
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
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
import java.util.concurrent.Executor

/**
 * Testul care justifica toata faza.
 *
 * Doua baze Room in memorie, un cloud fals care le leaga si numeroteaza
 * scrierile ca Firestore, si cele cinci scenarii obligatorii din spec 15.10.
 * Daca acest test trece, sincronizarea e corecta. Daca nu, restul nu conteaza.
 */
@RunWith(RobolectricTestRunner::class)
class DouaDispozitiveTest {

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()

    private lateinit var cloud: CloudFals
    private lateinit var a: Telefon
    private lateinit var b: Telefon

    /** Un telefon complet: baza proprie, motor de alarme propriu, sincronizator propriu. */
    private class Telefon(nume: String, cloud: CloudFals, start: Instant) {
        val ceas = CeasFix(start)
        val programator = ProgramatorFals()
        val db: MedPlannerDatabase
        val servicii: ServiciiDoze
        val sincronizator: Sincronizator

        init {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val direct = Executor { it.run() }
            db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryExecutor(direct)
                .setTransactionExecutor(direct)
                .build()

            val identitate = object : IdentitateDispozitiv {
                override val dispozitivId = nume
                override val gospodarieId = "gosp"
            }

            val doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), identitate)
            servicii = ServiciiDoze(
                doze = doze,
                tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate),
                persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate),
                regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
                motor = MotorAlarme(doze, programator, JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
                ceas = ceas,
                miscariStoc = db.miscareStocDao(),
            )

            sincronizator = Sincronizator(
                outbox = Outbox(
                    db.persoanaDao(), db.tratamentDao(), db.dozaDao(), db.miscareStocDao(),
                    db.dispozitivDao(), db.gospodarieDao(), ceas,
                ),
                aplicator = AplicatorRemote(
                    baza = db,
                    persoane = db.persoanaDao(),
                    tratamente = db.tratamentDao(),
                    doze = db.dozaDao(),
                    miscari = db.miscareStocDao(),
                    dispozitive = db.dispozitivDao(),
                    gospodarii = db.gospodarieDao(),
                    stare = db.stareSincronizareDao(),
                ),
                transport = cloud.transport(),
                servicii = servicii,
                stare = db.stareSincronizareDao(),
                dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, identitate),
            )
        }
    }

    @Before
    fun pregateste() {
        cloud = CloudFals()
        a = Telefon("aaa", cloud, start)
        b = Telefon("bbb", cloud, start)
    }

    @After
    fun inchide() {
        a.db.close()
        b.db.close()
    }

    /**
     * Runde alternate pana cand nu mai are nimeni nimic de spus.
     *
     * Trei treceri ajung pentru orice scenariu de aici: una ca sa plece
     * modificarile, una ca sa vina inapoi corectiile, una ca sa se aseze.
     */
    private suspend fun sincronizeazaPanaLaLiniste() {
        repeat(3) {
            a.sincronizator.ruleaza("test")
            b.sincronizator.ruleaza("test")
        }
    }

    /**
     * Redenumeste tratamentul direct in baza, ca `modificatLa` sa poata fi ales
     * exact — prin servicii, marcajul vine de la `Ceas` si n-ai cum sa
     * construiesti o egalitate perfecta.
     *
     * `dispozitivOrigine` se rescrie, exact ca in `TratamentRepository.salveaza`.
     * Fara asta, doua editari facute pe telefoane diferite ar purta amandoua
     * originea CREATORULUI, iar departajarea la marcaje egale n-ar avea ce
     * compara: fiecare telefon ar ramane cu versiunea lui, pentru totdeauna.
     */
    private suspend fun Telefon.redenumeste(
        id: String,
        denumire: String,
        laMomentul: Long,
        origine: String,
    ) {
        val existent = db.tratamentDao().dupaIdInclusivSters(id)!!
        db.tratamentDao().insereaza(
            existent.copy(
                denumire = denumire,
                modificatLa = laMomentul,
                dispozitivOrigine = origine,
                sincronizatLa = null,
            )
        )
    }

    private suspend fun pregatesteTratamentPeAmandoua() {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        a.servicii.salveazaTratament(
            tratamentProgramat(ore = listOf(LocalTime.of(8, 0)), dataStart = LocalDate.of(2026, 9, 1))
        )
        sincronizeazaPanaLaLiniste()
    }

    @Test
    fun `scenariul 1 — ambele editeaza acelasi tratament offline si converg la reconectare`() = runTest {
        pregatesteTratamentPeAmandoua()

        cloud.offline = true
        a.redenumeste("tr-1", "Nolpaza", start.toEpochMilli() + 60_000L, origine = "aaa")
        b.redenumeste("tr-1", "Concor", start.toEpochMilli() + 120_000L, origine = "bbb")

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Ultima scriere castiga, si castiga la fel pe amandoua. Care anume a
        // castigat conteaza mai putin decat faptul ca nu s-au despartit.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Concor")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Concor")
    }

    @Test
    fun `scenariul 1 bis — la marcaje egale converg tot, fara sa se certe`() = runTest {
        pregatesteTratamentPeAmandoua()

        cloud.offline = true
        val acelasiMoment = start.toEpochMilli() + 60_000L
        a.redenumeste("tr-1", "Nolpaza", acelasiMoment, origine = "aaa")
        b.redenumeste("tr-1", "Concor", acelasiMoment, origine = "bbb")

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Departajarea dupa dispozitivOrigine: „aaa" < „bbb". Arbitrar, dar
        // identic pe ambele telefoane — altfel si-ar retrimite la nesfarsit
        // fiecare versiunea proprie.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
    }

    @Test
    fun `scenariul 2 — o confirmare bate o sarire, pe ambele telefoane`() = runTest {
        pregatesteTratamentPeAmandoua()

        val dozaId = a.db.dozaDao().aleTratamentului("tr-1").first().id
        cloud.offline = true

        a.ceas.avanseaza(3 * 3600)
        a.servicii.confirma(dozaId)

        b.ceas.avanseaza(4 * 3600) // B decide mai tarziu, dar gresit
        b.servicii.sari(dozaId)

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Pastila a fost inghitita. Un ceas nesincronizat nu sterge faptul.
        assertThat(a.db.dozaDao().dupaId(dozaId)?.stare).isEqualTo(StareDoza.LUATA)
        assertThat(b.db.dozaDao().dupaId(dozaId)?.stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `scenariul 3 — o editare de dupa o stergere readuce randul, pe ambele`() = runTest {
        pregatesteTratamentPeAmandoua()

        cloud.offline = true
        a.ceas.avanseaza(60)
        a.servicii.stergeTratament("tr-1")

        b.redenumeste("tr-1", "Nolpaza", start.toEpochMilli() + 120_000L, origine = "bbb")

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        // Regula din spec 15.6: o editare ulterioara unei stergeri readuce randul.
        // Cineva a sters din greseala si celalalt a continuat sa lucreze pe el.
        assertThat(a.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
        assertThat(b.db.tratamentDao().dupaId("tr-1")?.denumire).isEqualTo("Nolpaza")
    }

    @Test
    fun `scenariul 4 — o doza venita din afara re-armeaza alarma locala`() = runTest {
        assertThat(b.programator.armata()).isNull()

        pregatesteTratamentPeAmandoua()

        // B n-a facut nimic; a primit doze si si-a armat singur alarma din
        // propriul Room. Programarile nu se replica, datele da.
        val primaLaB = b.db.dozaDao().urmatoareaScadenta(b.ceas.acum().toEpochMilli())
        assertThat(primaLaB).isNotNull()
        assertThat(b.programator.armata()?.dozaId).isEqualTo(primaLaB!!.id)
    }

    @Test
    fun `scenariul 5 — o runda intrerupta nu pierde nimic si nu avanseaza cursorul`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))

        cloud.offline = true
        val raport = a.sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        assertThat(a.db.stareSincronizareDao().cursor()).isEqualTo(0L)
        // Nimic nu s-a marcat ca trimis, deci nimic nu s-a pierdut.
        assertThat(a.db.persoanaDao().deTrimis()).isNotEmpty()

        cloud.offline = false
        sincronizeazaPanaLaLiniste()

        assertThat(b.db.persoanaDao().dupaId("pers-1")?.nume).isEqualTo("Maria")
    }

    @Test
    fun `randurile de date nu circula la nesfarsit intre telefoane`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        sincronizeazaPanaLaLiniste()

        // Dupa ce totul s-a asezat, nicio persoana, niciun tratament si nicio
        // doza nu mai are ce cauta in outbox.
        val ramase = Outbox(
            a.db.persoanaDao(), a.db.tratamentDao(), a.db.dozaDao(), a.db.miscareStocDao(),
            a.db.dispozitivDao(), a.db.gospodarieDao(), a.ceas,
        ).aduna()

        assertThat(ramase.persoane).isEmpty()
        assertThat(ramase.tratamente).isEmpty()
        assertThat(ramase.doze).isEmpty()
        assertThat(ramase.miscariStoc).isEmpty()
    }

    @Test
    fun `semnul de viata pleaca la fiecare runda, deliberat`() = runTest {
        a.servicii.salveazaPersoana(persoana(nume = "Maria"))
        sincronizeazaPanaLaLiniste()

        val raport = a.sincronizator.ruleaza("test")

        // Sincronizarea NU se linisteste complet, si asta e scopul: randul
        // propriu e pulsul dupa care celalalt telefon judeca daca datele mele
        // sunt proaspete. Un rand mic la fiecare 15 minute e pretul informatiei
        // care distinge „n-a confirmat" de „telefonul e mort".
        assertThat(raport.trimise).isEqualTo(1)
    }

    @Test
    fun `starea finala e identica pe ambele telefoane`() = runTest {
        pregatesteTratamentPeAmandoua()

        b.ceas.avanseaza(10)
        b.servicii.salveazaTratament(
            tratamentProgramat(
                id = "tr-2",
                ore = listOf(LocalTime.of(20, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
            )
        )
        sincronizeazaPanaLaLiniste()

        val laA = a.db.tratamentDao().toateActive().map { "${it.id}:${it.denumire}" }.sorted()
        val laB = b.db.tratamentDao().toateActive().map { "${it.id}:${it.denumire}" }.sorted()

        assertThat(laA).isEqualTo(laB)
        assertThat(laA).hasSize(2)
    }
}
