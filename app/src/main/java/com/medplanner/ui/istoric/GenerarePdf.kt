package com.medplanner.ui.istoric

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.view.View
import android.view.ViewGroup
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.core.content.FileProvider
import com.medplanner.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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

        // Fiecare raport e un instantaneu complet al istoricului medical.
        // Cache-ul nu se goleste singur decat sub presiune de stocare, adica pe
        // un telefon cu spatiu liber — niciodata. Stergem la generare, nu dupa
        // trimitere: clientul de e-mail citeste URI-ul asincron, uneori mult
        // dupa ce selectorul s-a inchis.
        runCatching { folder.listFiles()?.forEach { it.delete() } }

        // Doar numele simplu, ca in StocarePoze.fisier. Azi numele vine din
        // `numeRaport`, care normalizeaza orice; regula sta aici ca sa ramana
        // adevarata si pentru al doilea apelant, care inca nu exista.
        val fisier = File(folder, File(numeFisier).name)

        val latimeUtila = LATIME_PAGINA - 2 * MARGINE
        val inaltimeUtila = INALTIME_PAGINA - 2 * MARGINE

        // Latimea in pixeli fizici, nu in puncte PDF.
        //
        // WebView isi imparte latimea la densitate ca sa obtina viewportul CSS.
        // Cerandu-i 523 de pixeli pe un ecran cu densitate 2,6 ar randa intr-un
        // viewport de ~200 CSS px: fontul ar iesi urias pe hartie, tabelele s-ar
        // strivi, iar raportul ar arata altfel pe fiecare telefon. Cerem pixeli,
        // apoi scalam canvasul inapoi la puncte.
        val densitate = context.resources.displayMetrics.density
        val latimeFizica = (latimeUtila * densitate).toInt().coerceAtLeast(1)

        // WebView-ul trebuie sa fie ATASAT la o fereastra ca sa randeze.
        //
        // Neatasat, `draw` iese fara sa scrie nimic: motorul de randare nu-si
        // porneste suprafata, iar `measure`/`layout` chemate de mana nu tin locul
        // atasarii. Rezultatul e un PDF valid, cu pagini de dimensiunea corecta,
        // complet albe — greu de banuit, fiindca fisierul exista si are octeti in
        // el. Il punem invizibil in ierarhia activitatii, cat dureaza randarea.
        val radacina = activitateDin(context)?.window?.decorView as? ViewGroup
            ?: return@withContext null

        val webView = WebView(context)

        // Canvasul unui PdfDocument e software. Un View lasat pe layer hardware
        // nu se deseneaza pe el.
        webView.setLayerType(View.LAYER_TYPE_SOFTWARE, null)
        webView.alpha = 0f

        // `draw` deseneaza si barele de derulare ale WebView-ului: fara asta, pe
        // marginea dreapta a fiecarei pagini PDF apare o dunga gri verticala.
        webView.isVerticalScrollBarEnabled = false
        webView.isHorizontalScrollBarEnabled = false

        // FrameLayout.LayoutParams, nu ViewGroup.LayoutParams: decorView e un
        // FrameLayout, iar acesta isi masoara copiii cu margini si face cast la
        // MarginLayoutParams. Cu parametrii de baza, aplicatia se opreste la
        // primul pas de masurare.
        radacina.addView(webView, FrameLayout.LayoutParams(latimeFizica, 1))

        try {
            // Asteptam randarea: un WebView neincarcat deseneaza o pagina alba,
            // iar esecul ar fi tacut — un PDF valid, gol, trimis medicului.
            val incarcat: Boolean = suspendCancellableCoroutine { continuare ->
                webView.webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView, url: String?) {
                        if (continuare.isActive) continuare.resume(true)
                    }
                }
                webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
            }
            if (!incarcat) return@withContext null

            // `onPageFinished` spune ca s-a terminat incarcarea, nu ca s-a asezat
            // randarea. Asteptam pana cand continutul chiar are inaltime.
            //
            // Pana la cinci secunde, si sunt necesare: la prima folosire din
            // viata procesului, WebView isi porneste motorul, iar masuratoarea
            // iese zero mult dupa `onPageFinished`. Cu o asteptare scurta,
            // primul raport cerut dupa deschiderea aplicatiei esua mereu, si
            // abia al doilea reusea.
            var inaltimeContinut = 0
            var incercari = 0
            while (inaltimeContinut <= 0 && incercari < 50) {
                incercari++
                delay(100)
                webView.measure(
                    View.MeasureSpec.makeMeasureSpec(latimeFizica, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
                )
                inaltimeContinut = webView.measuredHeight
            }

            if (inaltimeContinut <= 0) return@withContext null

            // Inaltimea reala in parametrii de layout, nu doar in `layout()`.
            //
            // Il atasasem cu un pixel inaltime, ca sa nu tulbure ecranul. Dar
            // ierarhia isi reface layout-ul inainte de desenare si il readuce la
            // acel pixel, oricat i-am fi cerut noi de mana — iar din tot raportul
            // se desena o dunga orizontala de exact un pixel.
            webView.layoutParams = FrameLayout.LayoutParams(latimeFizica, inaltimeContinut)
            suspendCancellableCoroutine { continuare ->
                webView.post { if (continuare.isActive) continuare.resume(Unit) }
            }
            webView.layout(0, 0, latimeFizica, inaltimeContinut)

            // Inaltimea unei pagini, tot in pixeli fizici — aceeasi unitate ca
            // `inaltimeContinut`, altfel numarul de pagini ar fi gresit.
            val inaltimeFizica = (inaltimeUtila * densitate).coerceAtLeast(1f)

            val document = PdfDocument()
            val numarPagini = ceil(inaltimeContinut.toDouble() / inaltimeFizica)
                .toInt()
                .coerceAtLeast(1)

            val scris = runCatching {
                for (index in 0 until numarPagini) {
                    val pagina = document.startPage(
                        PdfDocument.PageInfo.Builder(
                            LATIME_PAGINA,
                            INALTIME_PAGINA,
                            index + 1,
                        ).create()
                    )

                    // Clip inainte de scalare si translatare: fara el, inceputul
                    // paginii urmatoare s-ar desena in marginea de jos a acesteia.
                    // Clipul e in puncte, restul in pixeli — de aceea in ordinea asta.
                    pagina.canvas.save()
                    pagina.canvas.clipRect(
                        MARGINE,
                        MARGINE,
                        LATIME_PAGINA - MARGINE,
                        INALTIME_PAGINA - MARGINE,
                    )
                    pagina.canvas.translate(MARGINE.toFloat(), MARGINE.toFloat())
                    pagina.canvas.scale(1f / densitate, 1f / densitate)
                    pagina.canvas.translate(0f, -index * inaltimeFizica)
                    webView.draw(pagina.canvas)
                    pagina.canvas.restore()

                    document.finishPage(pagina)
                }
                FileOutputStream(fisier).use { document.writeTo(it) }
            }.isSuccess

            document.close()

            return@withContext if (scris && fisier.length() > 0) fisier else null
        } finally {
            // Scos din ierarhie orice s-ar intampla mai sus: un WebView invizibil
            // uitat in decorView ar ramane acolo cat traieste activitatea.
            radacina.removeView(webView)
            webView.destroy()
        }
    }

/**
 * Activitatea din spatele unui context de Compose.
 *
 * `LocalContext.current` da un ContextWrapper, nu direct activitatea; fara
 * desfacerea asta n-am avea unde atasa WebView-ul.
 */
private fun activitateDin(context: Context): Activity? {
    var curent = context
    while (curent is ContextWrapper) {
        if (curent is Activity) return curent
        curent = curent.baseContext
    }
    return null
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
