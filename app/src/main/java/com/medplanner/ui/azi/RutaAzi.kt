package com.medplanner.ui.azi

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import com.medplanner.data.db.proiectie.DozaCuContext
import java.time.LocalTime

/**
 * Gazduieste starea de interfata a ecranului Azi — ce doza e deschisa in panou.
 * [EcranAzi] ramane pur: stare in, apeluri afara, ca sa poata fi testat.
 */
@Composable
fun RutaAzi(model: ModelAzi = hiltViewModel()) {
    val stare by model.stare.collectAsState()
    val avertisment by model.avertismentLaNevoie.collectAsState()
    var dozaDeschisa by remember { mutableStateOf<DozaCuContext?>(null) }

    EcranAzi(
        stare = stare,
        oraCurenta = LocalTime.now(),
        laApasareDoza = { dozaDeschisa = it },
        laFiltrare = model::filtreazaPersoana,
        laMarcheazaToate = { model.marcheazaToateSarite() },
        laAmLuatAcum = { model.amLuatAcum(it) },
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
                model.confirma(doza.doza.id)
                dozaDeschisa = null
            },
            laAmLuatLaOra = { ora ->
                model.confirmaLaOra(doza.doza.id, ora).also { rezultat ->
                    if (rezultat is RezultatConfirmare.Reusit) dozaDeschisa = null
                }
            },
            laAmanare = { minute ->
                model.amana(doza.doza.id, minute.toLong())
                dozaDeschisa = null
            },
            laSarPeste = {
                model.sari(doza.doza.id)
                dozaDeschisa = null
            },
        )
    }
}
