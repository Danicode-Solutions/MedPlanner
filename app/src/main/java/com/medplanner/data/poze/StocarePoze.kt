package com.medplanner.data.poze

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.medplanner.domain.poze.CALITATE_JPEG
import com.medplanner.domain.poze.Dimensiuni
import com.medplanner.domain.poze.dimensiuniTinta
import com.medplanner.domain.poze.esantionare
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pozele cutiilor, in stocarea interna a aplicatiei.
 *
 * `filesDir/photos/<uuid>.jpg` — inaccesibil altor aplicatii fara root, aceeasi
 * promisiune ca datele din spec, sectiunea 10.
 */
@Singleton
class StocarePoze @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    val folder: File by lazy { File(context.filesDir, SUBFOLDER).apply { mkdirs() } }

    /**
     * Salveaza redimensionat si intoarce calea relativa, sau `null` daca fluxul
     * nu era o imagine.
     *
     * `null` si nu o exceptie: utilizatorul poate alege orice fisier din
     * selectorul de sistem, iar un PDF ales din greseala nu e o eroare de
     * program, e o alegere gresita care merita un mesaj, nu o prabusire.
     */
    suspend fun salveaza(intrare: InputStream): String? = withContext(Dispatchers.IO) {
        val octeti = runCatching { intrare.readBytes() }.getOrNull() ?: return@withContext null

        // Prima trecere citeste doar dimensiunile, fara sa aloce pixelii.
        val masuri = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(octeti, 0, octeti.size, masuri)
        if (masuri.outWidth <= 0 || masuri.outHeight <= 0) return@withContext null

        val originale = Dimensiuni(masuri.outWidth, masuri.outHeight)
        val tinta = dimensiuniTinta(originale)

        val optiuni = BitmapFactory.Options().apply {
            inSampleSize = esantionare(originale, tinta)
        }
        val decodata = BitmapFactory.decodeByteArray(octeti, 0, octeti.size, optiuni)
            ?: return@withContext null

        val scalata = if (decodata.width == tinta.latime && decodata.height == tinta.inaltime) {
            decodata
        } else {
            Bitmap.createScaledBitmap(decodata, tinta.latime, tinta.inaltime, true)
        }

        val nume = "${UUID.randomUUID()}.jpg"
        val fisier = File(folder, nume)
        runCatching {
            fisier.outputStream().use { scalata.compress(Bitmap.CompressFormat.JPEG, CALITATE_JPEG, it) }
        }.getOrElse { return@withContext null }

        "$SUBFOLDER/$nume"
    }

    /**
     * Fisierul unei cai relative.
     *
     * Calea vine din baza, care vine din sincronizare, care vine de pe alt
     * telefon — nu e input de incredere. De aceea se reconstruieste din numele
     * simplu, nu se concateneaza: un `../../../etc/passwd` isi pierde partea de
     * traversare, ramanand doar `passwd`, cautat in interiorul folderului.
     */
    fun fisier(cale: String): File = File(folder, File(cale).name)

    fun exista(cale: String): Boolean {
        val fisier = fisier(cale)
        return fisier.exists() && fisier.parentFile == folder
    }

    fun sterge(cale: String) {
        runCatching { fisier(cale).delete() }
    }

    suspend fun toateCaile(): List<String> = withContext(Dispatchers.IO) {
        folder.listFiles()?.map { "$SUBFOLDER/${it.name}" } ?: emptyList()
    }

    companion object {
        const val SUBFOLDER = "photos"
    }
}
