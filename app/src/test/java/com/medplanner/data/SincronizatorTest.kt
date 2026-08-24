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
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.Outbox
import com.medplanner.data.sincronizare.Sincronizator
import com.medplanner.data.sincronizare.TransportNeconfigurat
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dozaEntity
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class SincronizatorTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var transport: TransportFals
    private lateinit var sincronizator: Sincronizator
    private lateinit var programator: ProgramatorFals
    private lateinit var servicii: ServiciiDoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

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
        transport = TransportFals()
        val doze = dozaRepository(db, ceas)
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
            transport = transport,
            servicii = servicii,
            stare = db.stareSincronizareDao(),
            dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, identitate),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `randurile locale nesincronizate se impinge`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))

        val raport = sincronizator.ruleaza("test")

        assertThat(transport.impinse).hasSize(1)
        assertThat(transport.impinse.single().persoane.map { it.id }).containsExactly("p1")
        assertThat(raport.trimise).isEqualTo(1)
    }

    @Test
    fun `nu se impinge nimic cand nu e nimic de trimis`() = runTest {
        sincronizator.ruleaza("test")

        // O runda goala nu trebuie sa coste o scriere in retea.
        assertThat(transport.impinse).isEmpty()
    }

    @Test
    fun `randurile extrase se aplica local`() = runTest {
        transport.deExtras = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p9", nume = "Ion", modificatLa = 100, sincronizatLa = 100)),
            cursorNou = 1L,
        )

        sincronizator.ruleaza("test")

        assertThat(db.persoanaDao().dupaId("p9")?.nume).isEqualTo("Ion")
    }

    @Test
    fun `o doza venita din afara re-armeaza alarma`() = runTest {
        transport.deExtras = LotSincronizare(
            doze = listOf(
                dozaEntity(
                    id = "d1",
                    programatLa = start.plusSeconds(3600).toEpochMilli(),
                    modificatLa = 100,
                )
            ),
            cursorNou = 1L,
        )

        sincronizator.ruleaza("test")

        // Intrarea in plus din spec 15.5 la lista de re-armare din 7: dozele s-au
        // schimbat sub picioarele motorului, deci alarma trebuie reevaluata.
        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
    }

    @Test
    fun `un lot fara doze nu re-armeaza degeaba`() = runTest {
        transport.deExtras = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p9", modificatLa = 100, sincronizatLa = 100)),
            cursorNou = 1L,
        )

        sincronizator.ruleaza("test")

        assertThat(programator.armari).isEmpty()
    }

    @Test
    fun `o impingere esuata nu marcheaza randurile ca trimise`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))
        transport.esueazaLaImpingere = true

        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        // Randul ramane in outbox: altfel o cadere de retea ar sterge tacut o
        // modificare de pe celalalt telefon, pentru totdeauna.
        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `o extragere esuata nu misca cursorul`() = runTest {
        transport.esueazaLaExtragere = true

        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).isNotNull()
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(0L)
    }

    @Test
    fun `fara transport configurat outbox-ul nu se atinge`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))
        val fara = Sincronizator(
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
            transport = TransportNeconfigurat(),
            servicii = servicii,
            stare = db.stareSincronizareDao(),
            dispozitive = DispozitivRepository(db.dispozitivDao(), ceas, identitate),
        )

        val raport = fara.ruleaza("test")

        // O impingere care „reuseste" in gol ar marca randurile ca trimise si
        // le-ar pierde definitiv. Si nu are rost sa se reincerce: nu e o
        // problema de retea, e o stare in care telefonul n-are cu cine vorbi.
        assertThat(raport.meritaReincercat).isFalse()
        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un esec nu arunca, ci se raporteaza`() = runTest {
        db.persoanaDao().insereaza(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = null))
        transport.esueazaLaImpingere = true

        // Sincronizarea ruleaza dintr-un Worker de fundal. O exceptie aruncata
        // acolo devine o notificare de „aplicatia s-a oprit"; un raport devine o
        // linie in ecranul de stare.
        val raport = sincronizator.ruleaza("test")

        assertThat(raport.esec).contains("impingere")
    }
}
