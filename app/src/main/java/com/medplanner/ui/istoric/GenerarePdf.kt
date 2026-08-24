package com.medplanner.ui.istoric

import android.content.Context
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.core.content.FileProvider
import com.medplanner.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume
import kotlin.math.ceil

/** A4 in puncte PostScript, 72 pe inch — unitatea in care masoara PdfDocument. */
private const val LATIME_PAGINA = 595
private const val INALTIME_PAGINA = 842

/** Jumatate de inch de jur imprejur. Sub atat, imprimantele taie din text. */
private const val MARGINE = 36

/**
 * HTML → PDF, fara dialogul de imprimare.
 *
 * Avem nevoie de calea fisierului ca sa-l putem trimite mai departe prin
 * ACTION_SEND. Dialogul PrintManager n-ar spune-o niciodata: utilizatorul alege
 * acolo unde salveaza, iar noi ramanem fara nimic in mana.
 *
 * Traseul evident — `WebView.createPrintDocumentAdapter` condus de noi — nu se
 * poate compila. `PrintDocumentAdapter.LayoutResultCallback` si
 * `WriteResultCallback` au constructori vizibili doar in pachetul
 * `android.print`, deci adaptorul poate fi condus exclusiv de sistem. Ramane
 * desenarea WebView-ului deja randat pe canvasul fiecarei pagini.
 *
 * Ruta HTML si nu desenarea textului de mana: WebView-ul rezolva tabelele,
 * fonturile si diacriticele. Noi rezolvam doar taierea in pagini. Vezi spec,
 * sectiunea 9.2.
 *
 * Ruleaza pe firul principal — WebView nu exista in afara lui.
 */
suspend fun genereazaPdf(context: Context, html: String, numeFisier: String): File? =
    withContext(Dispatchers.Main) {
        val folder = File(context.cacheDir, "rapoarte").apply { mkdirs() }
        val fisier = File(folder, numeFisier)

        val webView = WebView(context)

        // Asteptam randarea: un WebView neincarcat deseneaza o pagina alba, iar
        // esecul ar fi tacut — un PDF valid, gol, trimis medicului.
        val incarcat: Boolean = suspendCancellableCoroutine { continuare ->
            webView.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    if (continuare.isActive) continuare.resume(true)
                }
            }
            webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
        }
        if (!incarcat) return@withContext null

        val latimeUtila = LATIME_PAGINA - 2 * MARGINE
        val inaltimeUtila = INALTIME_PAGINA - 2 * MARGINE

        // Latime fixa, inaltime cat iese: asa aflam cate pagini trebuie.
        webView.measure(
            View.MeasureSpec.makeMeasureSpec(latimeUtila, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        webView.layout(0, 0, latimeUtila, webView.measuredHeight)

        val inaltimeContinut = webView.measuredHeight
        if (inaltimeContinut <= 0) return@withContext null

        val document = PdfDocument()
        val numarPagini = ceil(inaltimeContinut.toDouble() / inaltimeUtila)
            .toInt()
            .coerceAtLeast(1)

        val scris = runCatching {
            for (index in 0 until numarPagini) {
                val pagina = document.startPage(
                    PdfDocument.PageInfo.Builder(LATIME_PAGINA, INALTIME_PAGINA, index + 1).create()
                )

                // Clip inainte de translatare: fara el, inceputul paginii
                // urmatoare s-ar desena in marginea de jos a acesteia.
                pagina.canvas.save()
                pagina.canvas.clipRect(
                    MARGINE,
                    MARGINE,
                    LATIME_PAGINA - MARGINE,
                    INALTIME_PAGINA - MARGINE,
                )
                pagina.canvas.translate(
                    MARGINE.toFloat(),
                    (MARGINE - index * inaltimeUtila).toFloat(),
                )
                webView.draw(pagina.canvas)
                pagina.canvas.restore()

                document.finishPage(pagina)
            }
            FileOutputStream(fisier).use { document.writeTo(it) }
        }.isSuccess

        document.close()

        if (scris && fisier.length() > 0) fisier else null
    }

/**
 * Deschide selectorul de aplicatii pentru trimitere.
 *
 * FLAG_GRANT_READ_URI_PERMISSION: fara el, aplicatia care primeste URI-ul nu-l
 * poate citi, iar utilizatorul vede un mesaj de eroare in Gmail, nu in
 * MedPlanner — genul de defect pe care nimeni nu-l raporteaza inapoi.
 */
fun trimitePdf(context: Context, fisier: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fisiere", fisier)

    val trimitere = Intent(Intent.ACTION_SEND).apply {
        type = "application/pdf"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.raport_subiect))
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    runCatching {
        context.startActivity(
            Intent.createChooser(trimitere, context.getString(R.string.raport_trimite))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
