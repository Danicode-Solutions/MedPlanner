package com.medplanner.ui.comun

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
 * Selector de data.
 *
 * [laStergere] apare doar cand data e optionala; fara el nu exista drum inapoi
 * dintr-o valoare completata din greseala.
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

    AlertDialog(
        onDismissRequest = laRenuntare,
        confirmButton = {
            TextButton(onClick = {
                stare.selectedDateMillis?.let {
                    laAlegere(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                }
            }) { Text("Alege") }
        },
        dismissButton = {
            if (laStergere != null) {
                TextButton(onClick = laStergere) { Text("Șterge data") }
            } else {
                TextButton(onClick = laRenuntare) { Text("Renunță") }
            }
        },
        text = { DatePicker(state = stare) },
    )
}
