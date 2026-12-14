package com.medplanner.ui.comun

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val FORMAT_DATA: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.forLanguageTag("ro"))

/** „23 august 2026" — nu „2026-08-23". */
fun dataInCuvinte(data: LocalDate): String = FORMAT_DATA.format(data)

/**
 * Latimea pe care o cere calendarul Material: 7 coloane de 48 dp plus marginile
 * lui. Sub ea, ultimele coloane ies din dialog — in romana, sambata si duminica.
 */
internal const val LATIME_CALENDAR_DP = 360f

/** Cat spatiu ramane liber in stanga si in dreapta dialogului pe un ecran ingust. */
private const val MARGINE_ECRAN_DP = 12f

/** Inaltimea maxima a dialogului, aceeasi ca la `DatePickerDialog`. */
private const val INALTIME_MAXIMA_DP = 568

/**
 * Cat se micsoreaza calendarul ca sa intre intreg pe un ecran de [latimeEcranDp].
 *
 * 1 cand incape; sub 1 pe telefoanele inguste sau cu „Dimensiunea afisarii"
 * marita. Nu coboara sub 0,6, ca zilele sa ramana destul de mari de atins.
 */
internal fun scaraCalendar(latimeEcranDp: Int): Float =
    ((latimeEcranDp - 2 * MARGINE_ECRAN_DP) / LATIME_CALENDAR_DP).coerceIn(0.6f, 1f)

/**
 * Selector de data.
 *
 * [laStergere] apare doar cand data e optionala; fara el nu exista drum inapoi
 * dintr-o valoare completata din greseala.
 *
 * Calendarul are nevoie de [LATIME_CALENDAR_DP]. Intr-un `AlertDialog` obisnuit
 * nu incapea pe telefoanele inguste si taia sambata si duminica, asa ca dialogul
 * isi alege singur latimea si, pe ecranele mai mici, se micsoreaza tot,
 * proportional ([scaraCalendar]). Densitatea micsorata se da in interiorul
 * dialogului, fiindca fereastra lui noua o reia pe cea a ecranului.
 *
 * Conversia trece prin UTC pentru ca `DatePicker` lucreaza cu milisecunde
 * epocale interpretate in UTC; folosirea fusului local ar deplasa data cu o zi
 * la anumite ore.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogData(
    initiala: LocalDate,
    laRenuntare: () -> Unit,
    laAlegere: (LocalDate) -> Unit,
    laStergere: (() -> Unit)? = null,
) {
    val stare = rememberDatePickerState(
        initialSelectedDateMillis = initiala.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )

    Dialog(
        onDismissRequest = laRenuntare,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val scara = scaraCalendar(LocalConfiguration.current.screenWidthDp)
        val densitate = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(densitate.density * scara, densitate.fontScale)
        ) {
            Surface(
                modifier = Modifier
                    .width(LATIME_CALENDAR_DP.dp)
                    .heightIn(max = INALTIME_MAXIMA_DP.dp)
                    // Ce ar fi anuntat `AlertDialog` pentru cititorul de ecran.
                    .semantics { paneTitle = "Alege data" },
                shape = DatePickerDefaults.shape,
                color = DatePickerDefaults.colors().containerColor,
                tonalElevation = DatePickerDefaults.TonalElevation,
            ) {
                Column(verticalArrangement = Arrangement.SpaceBetween) {
                    Box(Modifier.weight(1f, fill = false)) {
                        DatePicker(state = stare)
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.End)
                            .padding(end = 6.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (laStergere != null) {
                            TextButton(onClick = laStergere) { Text("Șterge data") }
                        } else {
                            TextButton(onClick = laRenuntare) { Text("Renunță") }
                        }
                        TextButton(onClick = {
                            stare.selectedDateMillis?.let {
                                laAlegere(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                            }
                        }) { Text("Alege") }
                    }
                }
            }
        }
    }
}
