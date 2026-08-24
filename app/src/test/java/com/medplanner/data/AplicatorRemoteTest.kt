package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.sincronizare.AplicatorRemote
import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.dozaEntity
import com.medplanner.fixturi.miscareEntity
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class AplicatorRemoteTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var aplicator: AplicatorRemote

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        aplicator = AplicatorRemote(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            stare = db.stareSincronizareDao(),
        )
    }

    @After
    fun inchide() = db.close()

    @Test
    fun `un rand nou remote se scrie local`() = runTest {
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)

        aplicator.aplica(LotSincronizare(persoane = listOf(remote), cursorNou = 1L))

        assertThat(db.persoanaDao().dupaId("p1")?.nume).isEqualTo("Maria")
    }

    @Test
    fun `un rand remote mai vechi nu suprascrie localul`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = null)
        )
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)

        val raport = aplicator.aplica(LotSincronizare(persoane = listOf(remote), cursorNou = 1L))

        assertThat(db.persoanaDao().dupaId("p1")?.nume).isEqualTo("Ioana")
        assertThat(raport.respinse).isEqualTo(1)
    }

    @Test
    fun `un rand aplicat nu se retrimite inapoi`() = runTest {
        val remote = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = null)

        aplicator.aplica(LotSincronizare(persoane = listOf(remote), cursorNou = 1L))

        // Scris cu sincronizatLa = modificatLa: altfel ar aparea in outbox si ar
        // fi trimis inapoi celui de la care tocmai a venit, la nesfarsit.
        val local = db.persoanaDao().dupaId("p1")!!
        assertThat(local.sincronizatLa).isEqualTo(local.modificatLa)
        assertThat(db.persoanaDao().deTrimis()).isEmpty()
    }

    @Test
    fun `un rand local mai nou ramane in outbox, ca sa plece dincolo`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = null)
        )

        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(
                    persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)
                ),
                cursorNou = 1L,
            )
        )

        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand local care castiga se remarcheaza pentru retrimitere`() = runTest {
        db.persoanaDao().insereaza(
            persoanaEntity(id = "p1", nume = "Ioana", modificatLa = 200, sincronizatLa = 200)
        )

        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(
                    persoanaEntity(id = "p1", nume = "Maria", modificatLa = 100, sincronizatLa = 100)
                ),
                cursorNou = 3L,
            )
        )

        // Localul era deja marcat ca trimis, deci n-ar mai fi plecat niciodata.
        // Fara remarcare, celalalt telefon ramane cu versiunea pierzatoare pe veci.
        assertThat(db.persoanaDao().deTrimis().map { it.id }).containsExactly("p1")
    }

    @Test
    fun `un rand identic nu se remarcheaza, ca sa nu bucleze la infinit`() = runTest {
        val rand = persoanaEntity(id = "p1", nume = "Maria", modificatLa = 200, sincronizatLa = 200)
        db.persoanaDao().insereaza(rand)

        aplicator.aplica(LotSincronizare(persoane = listOf(rand), cursorNou = 3L))

        // Doua randuri identice: fuziunea nu are ce alege, dar nici n-are ce
        // corecta. Remarcarea neconditionata ar trimite randul inainte si inapoi
        // intre telefoane la fiecare runda, pentru totdeauna.
        assertThat(db.persoanaDao().deTrimis()).isEmpty()
    }

    @Test
    fun `o confirmare remote bate o stare in asteptare locala mai noua`() = runTest {
        db.dozaDao().insereaza(
            listOf(dozaEntity(id = "d1", programatLa = 1000, stare = StareDoza.IN_ASTEPTARE, modificatLa = 200))
        )
        val remote = dozaEntity(
            id = "d1",
            programatLa = 1000,
            stare = StareDoza.LUATA,
            confirmatLa = 1100,
            modificatLa = 100,
        )

        aplicator.aplica(LotSincronizare(doze = listOf(remote), cursorNou = 1L))

        assertThat(db.dozaDao().dupaId("d1")?.stare).isEqualTo(StareDoza.LUATA)
    }

    @Test
    fun `raportul spune daca s-au atins doze`() = runTest {
        val faraDoze = aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
                cursorNou = 1L,
            )
        )
        val cuDoze = aplicator.aplica(
            LotSincronizare(doze = listOf(dozaEntity(id = "d1", programatLa = 1000)), cursorNou = 2L)
        )

        // Sincronizatorul re-armeaza alarma doar cand e cazul.
        assertThat(faraDoze.aAtinsDoze).isFalse()
        assertThat(cuDoze.aAtinsDoze).isTrue()
    }

    @Test
    fun `cursorul ia valoarea data de transport, nu marcajul randurilor`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
                cursorNou = 7L,
            )
        )

        // Un cursor calculat din `modificatLa` ar pierde randurile retrimise:
        // marcajul unei confirmari vechi e mai mic decat cursorul celuilalt
        // telefon, deci n-ar ajunge niciodata acolo.
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(7L)
    }

    @Test
    fun `un lot gol nu misca cursorul`() = runTest {
        aplicator.aplica(
            LotSincronizare(
                persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
                cursorNou = 5L,
            )
        )

        aplicator.aplica(LotSincronizare())

        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(5L)
    }

    @Test
    fun `o aplicare care esueaza la mijloc nu avanseaza cursorul si nu scrie nimic`() = runTest {
        // Persoanele se scriu inaintea miscarilor de stoc, deci cand miscarile
        // cad, persoana era deja scrisa — exact cazul care trebuie sa se anuleze.
        val aplicatorFragil = AplicatorRemote(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = MiscareStocDaoCareArunca(db.miscareStocDao()),
            dispozitive = db.dispozitivDao(),
            gospodarii = db.gospodarieDao(),
            stare = db.stareSincronizareDao(),
        )

        val lot = LotSincronizare(
            persoane = listOf(persoanaEntity(id = "p1", modificatLa = 100, sincronizatLa = 100)),
            miscariStoc = listOf(miscareEntity(id = "m1", modificatLa = 100)),
            cursorNou = 9L,
        )

        runCatching { aplicatorFragil.aplica(lot) }

        // Totul sau nimic. Un cursor avansat peste o aplicare esuata pierde
        // definitiv modificarile sarite — nimeni nu le mai cere vreodata.
        assertThat(db.stareSincronizareDao().cursor()).isEqualTo(0L)
        assertThat(db.persoanaDao().dupaId("p1")).isNull()
    }
}

/** Simuleaza o scriere care cade la mijlocul tranzactiei. */
private class MiscareStocDaoCareArunca(
    real: MiscareStocDao,
) : MiscareStocDao by real {
    override suspend fun insereaza(miscare: MiscareStocEntity): Unit = error("scriere esuata")
}
