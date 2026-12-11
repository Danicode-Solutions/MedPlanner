package com.medplanner.domain.raport

import com.medplanner.domain.istoric.StatisticiIstoric
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.prezentare.caProcent
import com.medplanner.domain.prezentare.dozeLuateDin
import java.time.LocalDate
import java.time.LocalTime

/**
 * HTML-ul complet al raportului dus la medic, ca sir, testabil fara WebView.
 *
 * Pur — nicio dependenta de Android — asa incat escaparea si continutul se
 * verifica pe sir, pe JVM. Documentul asta trece mai departe prin WebView
 * (Task 10) ca sa devina PDF; diacriticele sunt motivul pentru care ruta HTML
 * a fost aleasa in locul desenarii pe Canvas (spec 9.2/9.3) — de aceea
 * declara explicit `charset="utf-8"`.
 *
 * Un raport fara nicio doza in perioada aleasa tot produce un document
 * valid: sectiunea de jurnal explica lipsa in loc sa ramana goala, si nimic
 * de aici nu arunca pe liste goale sau pe campuri nule din antet.
 */
fun htmlRaport(raport: RaportMedic): String = buildString {
    append("<!DOCTYPE html>\n")
    append("<html lang=\"ro\">\n")
    append("<head>\n")
    append("<meta charset=\"utf-8\">\n")
    append("<title>Raport MedPlanner</title>\n")
    append("<style>").append(STIL_RAPORT).append("</style>\n")
    append("</head>\n")
    append("<body>\n")
    append(antetHtml(raport.antet))
    append(tratamenteHtml(raport.tratamente))
    append(statisticiHtml(raport.statistici))
    append(aderentaHtml(raport.aderentaPeMedicament))
    append(jurnalHtml(raport.jurnal))
    append(avertismentHtml())
    append("</body>\n")
    append("</html>\n")
}

private val STIL_RAPORT = """
    body { font-family: sans-serif; color: #222; margin: 24px; }
    h1 { font-size: 20px; margin-bottom: 4px; }
    h2 { font-size: 16px; margin-top: 24px; margin-bottom: 8px; }
    table { width: 100%; border-collapse: collapse; margin-bottom: 12px; }
    th, td { border: 1px solid #ccc; padding: 6px 8px; text-align: left; font-size: 13px; }
    th { background: #f0f0f0; }
    .antet p { margin: 2px 0; font-size: 13px; }
    .avertisment {
        margin-top: 32px; padding-top: 8px; border-top: 1px solid #ccc;
        font-size: 11px; color: #555; font-style: italic;
    }
""".trimIndent()

private fun antetHtml(antet: AntetRaport): String = buildString {
    append("<h1>Raport MedPlanner</h1>\n")
    append("<div class=\"antet\">\n")
    append("<p><strong>Pacient:</strong> ${esc(antet.numePersoana)}</p>\n")
    antet.dataNasterii?.let {
        append("<p><strong>Data nașterii:</strong> ${formatData(it)}</p>\n")
    }
    antet.medicNume?.let {
        append("<p><strong>Medic:</strong> ${esc(it)}</p>\n")
    }
    append("<p><strong>Perioada raportului:</strong> ${formatData(antet.de)} – ${formatData(antet.panaLa)}</p>\n")
    append("<p><strong>Generat la:</strong> ${formatData(antet.generatLa)}</p>\n")
    append("</div>\n")
}

private fun tratamenteHtml(tratamente: List<TratamentInRaport>): String = buildString {
    append("<h2>Tratamente</h2>\n")
    if (tratamente.isEmpty()) {
        append("<p>Niciun tratament de raportat.</p>\n")
        return@buildString
    }
    append("<table>\n<thead><tr><th>Denumire</th><th>Doză</th><th>Descriere</th></tr></thead>\n<tbody>\n")
    tratamente.forEach {
        append(
            "<tr><td>${esc(it.denumire)}</td><td>${esc(it.doza)}</td>" +
                "<td>${esc(it.descriere)}</td></tr>\n"
        )
    }
    append("</tbody>\n</table>\n")
}

/**
 * Aceleasi cifre ca ecranul de Istoric — nicio recalculare aici. Cand nu
 * exista nicio doza trecuta, sectiunea nu are ce arata; explicatia pentru un
 * raport gol sta in jurnal, unde ii e locul firesc.
 */
private fun statisticiHtml(statistici: StatisticiIstoric): String = buildString {
    if (statistici.trecute == 0) return@buildString

    append("<h2>Aderență generală</h2>\n<div class=\"antet\">\n")
    statistici.aderenta?.let {
        append(
            "<p>Aderență: ${caProcent(it)}% — " +
                "${dozeLuateDin(statistici.luate, statistici.trecute)}</p>\n"
        )
    }
    statistici.intarziereMedieMinute?.let {
        append("<p>Întârziere medie: $it min</p>\n")
    }
    statistici.celMaiRatat?.let {
        append("<p>Cel mai des ratat: ${esc(it)}</p>\n")
    }
    append("</div>\n")
}

private fun aderentaHtml(lista: List<AderentaMedicament>): String = buildString {
    if (lista.isEmpty()) return@buildString

    append("<h2>Aderență pe medicament</h2>\n")
    append("<table>\n<thead><tr><th>Denumire</th><th>Luate</th><th>Procent</th></tr></thead>\n<tbody>\n")
    lista.forEach {
        val procent = it.procent?.let { p -> "${caProcent(p)}%" } ?: "necunoscut"
        append(
            "<tr><td>${esc(it.denumire)}</td><td>${it.luate} din ${it.trecute}</td>" +
                "<td>$procent</td></tr>\n"
        )
    }
    append("</tbody>\n</table>\n")
}

/**
 * Cronologic, cel mai vechi primul — asa cum il produce deja `construiesteRaport`.
 * Un jurnal gol e cazul unui raport fara nicio doza in perioada aleasa: nu o
 * exceptie, ci un tabel inlocuit cu o explicatie in cuvinte.
 */
private fun jurnalHtml(jurnal: List<IntrareRaport>): String = buildString {
    append("<h2>Jurnal</h2>\n")
    if (jurnal.isEmpty()) {
        append("<p>Nu există doze în perioada aleasă.</p>\n")
        return@buildString
    }
    append(
        "<table>\n<thead><tr><th>Zi</th><th>Ora</th><th>Denumire</th>" +
            "<th>Stare</th><th>Confirmat la</th></tr></thead>\n<tbody>\n"
    )
    jurnal.forEach {
        val confirmat = it.confirmatLaOra?.let(::formatOra) ?: "—"
        append(
            "<tr><td>${formatData(it.zi)}</td><td>${formatOra(it.ora)}</td>" +
                "<td>${esc(it.denumire)}</td><td>${stareInCuvinte(it.stare)}</td>" +
                "<td>$confirmat</td></tr>\n"
        )
    }
    append("</tbody>\n</table>\n")
}

private fun avertismentHtml(): String = "<p class=\"avertisment\">$AVERTISMENT_MEDICAL</p>\n"

/**
 * Aceeasi propozitie ca in ecranul de Setari (`EcranSetari.kt`). Hartia
 * ajunge la un medic, care trebuie sa stie ce citeste: o evidenta tinuta de
 * pacient, nu un document clinic.
 */
private val AVERTISMENT_MEDICAL =
    "MedPlanner nu oferă consiliere medicală și nu verifică interacțiuni între " +
        "medicamente. Este un instrument de evidență și memorie."

private fun stareInCuvinte(stare: StareDoza): String = when (stare) {
    StareDoza.LUATA -> "Luată"
    StareDoza.SARITA -> "Sărită"
    StareDoza.IN_ASTEPTARE -> "Neconfirmat"
}

private val LUNI_RO = listOf(
    "ianuarie", "februarie", "martie", "aprilie", "mai", "iunie",
    "iulie", "august", "septembrie", "octombrie", "noiembrie", "decembrie",
)

private fun formatData(data: LocalDate): String =
    "${data.dayOfMonth} ${LUNI_RO[data.monthValue - 1]} ${data.year}"

private fun formatOra(ora: LocalTime): String {
    fun pad(n: Int) = if (n < 10) "0$n" else "$n"
    return "${pad(ora.hour)}:${pad(ora.minute)}"
}

/**
 * Escapare, in ordinea care conteaza.
 *
 * `&` primul: daca ar veni dupa `<`, ar transforma „&lt;" deja produs in
 * „&amp;lt;", care se vede ca atare pe hartie. Fara TextUtils.htmlEncode sau
 * Html.escapeHtml — pachetul `domain` nu importa Android.
 */
private fun esc(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")
