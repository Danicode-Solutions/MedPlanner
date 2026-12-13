package com.medplanner.ui.azi

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.medplanner.data.db.proiectie.DozaCuContext
import kotlinx.coroutines.delay
import java.time.LocalDateTime

/**
 * Gazduieste starea de interfata a ecranului Azi — ce doza e deschisa in panou.
 * [EcranAzi] ramane pur: stare in, apeluri afara, ca sa poata fi testat.
 */
@Composable
fun RutaAzi(
    model: ModelAzi = hiltViewModel(),
    permisiuniIncomplete: Boolean = false,
    laConfigurare: () -> Unit = {},
    laPersoanaNoua: () -> Unit = {},
    aratSustinere: Boolean = false,
    laSustinere: () -> Unit = {},
) {
    val stare by model.stare.collectAsState()
    val avertisment by model.avertismentLaNevoie.collectAsState()
    var dozaDeschisa by remember { mutableStateOf<DozaCuContext?>(null) }
    // Comuna listei si panoului: panoul dispare pe loc dupa „Am luat", deci a
    // doua atingere a unei apasari duble cade pe lista de sub el.
    val garda = remember { GardaAtingeriDuble() }

    // Ora se reciteste la fiecare minut fix: o doza care intra in fereastra de
    // confirmare rapida isi primeste butonul fara sa astepte alta schimbare.
    // Doar cat ecranul e in fata; la revenire (telefon deblocat, aplicatie
    // redeschisa) se reciteste pe loc, nu abia la urmatorul minut fix — iar
    // modelul isi reciteste restantele. Cand trece miezul noptii, modelul trece
    // si el la ziua noua.
    val ciclu = LocalLifecycleOwner.current.lifecycle
    val acum by produceState(LocalDateTime.now(), ciclu) {
        ciclu.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            model.reciteste()
            value = LocalDateTime.now()
            while (true) {
                val momentul = LocalDateTime.now()
                // La fiecare minut, nu doar la miezul noptii: o doza a carei ora a
                // trecut trece in restante fara sa astepte o revenire pe ecran.
                // Doar mutarea unui Instant intr-un flux; filtrul si doza deschisa
                // in panou nu se ating.
                model.reciteste()
                value = momentul
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }

    EcranAzi(
        stare = stare,
        oraCurenta = acum.toLocalTime(),
        dataCurenta = acum.toLocalDate(),
        laApasareDoza = { dozaDeschisa = it },
        laFiltrare = model::filtreazaPersoana,
        laMarcheazaToate = { model.marcheazaToateSarite(it) },
        laAmLuatAcum = { model.amLuatAcum(it) },
        // Aceeasi scriere ca „Am luat" din panou: trece prin ServiciiDoze, deci
        // re-armeaza alarma si scade stocul ca oricare confirmare.
        laAmLuatRapid = { model.confirma(it.doza.id) },
        garda = garda,
        permisiuniIncomplete = permisiuniIncomplete,
        laConfigurare = laConfigurare,
        laPersoanaNoua = laPersoanaNoua,
        aratSustinere = aratSustinere,
        laSustinere = laSustinere,
    )

    // Avertismentul gardii: doza s-a inregistrat deja, textul doar informeaza.
    avertisment?.let { rezultat ->
        AlertDialog(
            onDismissRequest = model::inchideAvertismentul,
            text = { Text(textAvertisment(rezultat)) },
            confirmButton = {
                TextButton(onClick = model::inchideAvertismentul) { Text("Am înțeles") }
            },
        )
    }

    dozaDeschisa?.let { doza ->
        PanouConfirmare(
            doza = doza,
            amanari = model.setari.amanariDisponibile,
            laInchidere = { dozaDeschisa = null },
            laAmLuat = {
                garda.marcheaza()
                model.confirma(doza.doza.id)
                dozaDeschisa = null
            },
            laAmLuatLaOra = { ora ->
                model.confirmaLaOra(doza.doza.id, doza.doza.programatLocal, ora).also { rezultat ->
                    if (rezultat is RezultatConfirmare.Reusit) {
                        garda.marcheaza()
                        dozaDeschisa = null
                    }
                }
            },
            laAmanare = { minute ->
                garda.marcheaza()
                model.amana(doza.doza.id, minute.toLong())
                dozaDeschisa = null
            },
            laSarPeste = {
                garda.marcheaza()
                model.sari(doza.doza.id)
                dozaDeschisa = null
            },
        )
    }
}
