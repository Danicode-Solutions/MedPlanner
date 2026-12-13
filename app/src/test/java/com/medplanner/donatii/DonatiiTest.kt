package com.medplanner.donatii

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

// runCurrent, nu advanceUntilIdle: munca din backgroundScope nu conteaza ca "neinactiva" pentru advanceUntilIdle,
// deci colectorul de evenimente nu ar porni.
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DonatiiTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val client = ClientPlayFals()

    @Before
    fun curata() {
        context.getSharedPreferences("donatii", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun TestScope.donatii(): Donatii {
        val d = Donatii(client, MemorieDonatii(context), backgroundScope)
        runCurrent()
        return d
    }

    private fun plata(stare: StarePlata, produs: String = "donatie_25", token: String = "t1") =
        PlataPlay(token, listOf(produs), stare)

    @Test
    fun `fara Google Play cardul e indisponibil`() = runTest {
        client.conectat = false
        val d = donatii()
        d.pregateste()
        assertThat(d.stare.value.disponibilitate).isEqualTo(Disponibilitate.INDISPONIBIL)
    }

    @Test
    fun `fara produse create in Console cardul e indisponibil`() = runTest {
        client.produseDisponibile = emptyList()
        val d = donatii()
        d.pregateste()
        assertThat(d.stare.value.disponibilitate).isEqualTo(Disponibilitate.INDISPONIBIL)
    }

    @Test
    fun `o exceptie la conectare duce la indisponibil`() = runTest {
        client.exceptieLaConectare = IllegalStateException("gresit")
        val d = donatii()
        d.pregateste()
        assertThat(d.stare.value.disponibilitate).isEqualTo(Disponibilitate.INDISPONIBIL)
    }

    @Test
    fun `o exceptie la incarcarea produselor duce la indisponibil`() = runTest {
        client.exceptieLaProduse = IllegalStateException("gresit")
        val d = donatii()
        d.pregateste()
        assertThat(d.stare.value.disponibilitate).isEqualTo(Disponibilitate.INDISPONIBIL)
    }

    @Test
    fun `produsele apar in ordinea 10 25 50 cu pretul de la Play`() = runTest {
        client.produseDisponibile = listOf(
            ProdusDonatie("donatie_50", "50,00 lei"),
            ProdusDonatie("donatie_10", "10,00 lei"),
            ProdusDonatie("donatie_25", "25,00 lei"),
        )
        val d = donatii()
        d.pregateste()
        assertThat(d.stare.value.produse.map { it.id }).isEqualTo(Donatii.ID_URI)
        assertThat(d.stare.value.produse[0].pret).isEqualTo("10,00 lei")
        assertThat(d.stare.value.disponibilitate).isEqualTo(Disponibilitate.DISPONIBIL)
    }

    @Test
    fun `plata reusita se consuma si apare multumirea`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.aSustinut).isTrue()
        assertThat(MemorieDonatii(context).aSustinut).isTrue()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)
    }

    @Test
    fun `plata in asteptare nu se consuma`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.IN_ASTEPTARE))))
        runCurrent()
        assertThat(client.consumari).isEmpty()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.IN_ASTEPTARE)
        assertThat(d.stare.value.aSustinut).isFalse()
    }

    @Test
    fun `plata in asteptare confirmata ulterior se consuma`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.IN_ASTEPTARE))))
        runCurrent()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)
    }

    @Test
    fun `plata ramasa neconsumata e finalizata la pornire`() = runTest {
        client.platiExistenteRaspuns = listOf(plata(StarePlata.PLATITA))
        val d = donatii()
        d.finalizeazaPlatiExistente()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `aceeasi plata venita de doua ori se consuma o singura data`() = runTest {
        val p = plata(StarePlata.PLATITA)
        client.platiExistenteRaspuns = listOf(p)
        val d = donatii()
        d.finalizeazaPlatiExistente()
        client.emite(EvenimentPlata.Plati(listOf(p)))
        runCurrent()
        client.emite(EvenimentPlata.Plati(listOf(p)))
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
    }

    @Test
    fun `consumarea esuata nu marcheaza sustinerea si se reia`() = runTest {
        val p = plata(StarePlata.PLATITA)
        client.rezultatConsumare = RezultatConsumare.ESUAT
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(p)))
        runCurrent()
        assertThat(d.stare.value.aSustinut).isFalse()
        assertThat(d.stare.value.mesaj).isNotEqualTo(MesajDonatie.MULTUMIM)

        client.rezultatConsumare = RezultatConsumare.REUSIT
        client.platiExistenteRaspuns = listOf(p)
        d.finalizeazaPlatiExistente()
        assertThat(d.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `deja consumata se trateaza ca reusita`() = runTest {
        client.rezultatConsumare = RezultatConsumare.DEJA_CONSUMAT
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        assertThat(d.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `anularea nu arata eroare`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Anulata)
        runCurrent()
        assertThat(d.stare.value.mesaj).isNull()
    }

    @Test
    fun `eroarea din fluxul de plata arata mesajul de eroare`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Eroare)
        runCurrent()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.EROARE)
    }

    @Test
    fun `plata veche neconsumata semnalata de Play se finalizeaza`() = runTest {
        client.platiExistenteRaspuns = listOf(plata(StarePlata.PLATITA))
        val d = donatii()
        client.emite(EvenimentPlata.PlataVecheNeconsumata)
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)
    }

    @Test
    fun `plata pentru un produs necunoscut nu se consuma`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA, produs = "alt_produs"))))
        runCurrent()
        assertThat(client.consumari).isEmpty()
        assertThat(d.stare.value.aSustinut).isFalse()
    }

    @Test
    fun `asteptarea dispare cand plata nu mai e in asteptare`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.IN_ASTEPTARE))))
        runCurrent()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.IN_ASTEPTARE)
        client.platiExistenteRaspuns = emptyList()
        d.finalizeazaPlatiExistente()
        assertThat(d.stare.value.mesaj).isNull()
    }

    @Test
    fun `lansarea esuata arata eroare`() = runTest {
        client.lansareReusita = false
        val d = donatii()
        val activitate = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.doneaza(activitate, "donatie_10")
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.EROARE)
    }

    @Test
    fun `doneaza trimite id-ul ales`() = runTest {
        val d = donatii()
        val activitate = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.doneaza(activitate, "donatie_10")
        assertThat(client.lansari).containsExactly("donatie_10")
    }

    @Test
    fun `sustinerea salvata ramane dupa repornire`() = runTest {
        donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        val nou = Donatii(ClientPlayFals(), MemorieDonatii(context), backgroundScope)
        assertThat(nou.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `inchiderea mesajului il sterge`() = runTest {
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)
        d.inchideMesajul()
        assertThat(d.stare.value.mesaj).isNull()
    }

    @Test
    fun `revenirea fara donatie inceputa nu contacteaza Google Play`() = runTest {
        val d = donatii()
        d.laRevenire()
        runCurrent()
        assertThat(client.conectari).isEqualTo(0)
    }

    @Test
    fun `revenirea dupa o donatie inceputa finalizeaza platile ramase`() = runTest {
        MemorieDonatii(context).aInceputDonatie = true
        client.platiExistenteRaspuns = listOf(plata(StarePlata.PLATITA))
        val d = donatii()
        d.laRevenire()
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `revenirea la cine a sustinut deja cauta plati ramase`() = runTest {
        MemorieDonatii(context).aSustinut = true
        val d = donatii()
        d.laRevenire()
        runCurrent()
        assertThat(client.conectari).isEqualTo(1)
    }

    @Test
    fun `doneaza noteaza inceperea donatiei inainte de lansare`() = runTest {
        val d = donatii()
        var inMomentulLansarii: Boolean? = null
        client.laLansare = { inMomentulLansarii = MemorieDonatii(context).aInceputDonatie }
        val activitate = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.doneaza(activitate, "donatie_10")
        assertThat(inMomentulLansarii).isTrue()
    }

    @Test
    fun `plata veche in asteptare nu strica multumirea`() = runTest {
        val d = donatii()
        val poarta = CompletableDeferred<Unit>()
        client.platiExistenteRaspuns = listOf(plata(StarePlata.IN_ASTEPTARE))
        client.portaPlatiExistente = poarta
        launch { d.finalizeazaPlatiExistente() }
        runCurrent()

        // Intre timp plata a fost confirmata si consumata prin ascultator.
        client.emite(EvenimentPlata.Plati(listOf(plata(StarePlata.PLATITA))))
        runCurrent()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)

        poarta.complete(Unit)
        runCurrent()
        assertThat(d.stare.value.mesaj).isEqualTo(MesajDonatie.MULTUMIM)
    }

    @Test
    fun `doua procesari simultane ale aceleiasi plati consuma o singura data`() = runTest {
        val p = plata(StarePlata.PLATITA)
        val poarta = CompletableDeferred<Unit>()
        client.portaConsumare = poarta
        client.platiExistenteRaspuns = listOf(p)
        val d = donatii()
        client.emite(EvenimentPlata.Plati(listOf(p)))
        runCurrent()
        launch { d.finalizeazaPlatiExistente() }
        runCurrent()

        poarta.complete(Unit)
        runCurrent()
        assertThat(client.consumari).containsExactly("t1")
        assertThat(d.stare.value.aSustinut).isTrue()
    }

    @Test
    fun `al doilea tap pe donatie e ignorat pana vine un eveniment`() = runTest {
        val d = donatii()
        val activitate = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.doneaza(activitate, "donatie_10")
        d.doneaza(activitate, "donatie_10")
        assertThat(client.lansari).hasSize(1)

        client.emite(EvenimentPlata.Anulata)
        runCurrent()
        d.doneaza(activitate, "donatie_10")
        assertThat(client.lansari).hasSize(2)
    }

    @Test
    fun `revenirea in aplicatie deblocheaza donatia`() = runTest {
        val d = donatii()
        val activitate = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        d.doneaza(activitate, "donatie_10")
        d.laRevenire()
        runCurrent()
        d.doneaza(activitate, "donatie_10")
        assertThat(client.lansari).hasSize(2)
    }

    @Test
    fun `o exceptie din client nu ajunge la apelant`() = runTest {
        client.exceptieLaPlatiExistente = IllegalStateException("gresit")
        val d = donatii()
        val inainte = d.stare.value
        d.finalizeazaPlatiExistente()
        assertThat(d.stare.value).isEqualTo(inainte)
    }
}
