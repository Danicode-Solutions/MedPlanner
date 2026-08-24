package com.medplanner.data.poze

import com.medplanner.data.db.dao.TratamentDao
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sterge fisierele pe care nu le refera niciun tratament.
 *
 * Fiecare poza inlocuita si fiecare asistent abandonat la mijloc lasa un fisier
 * in urma. Nu multe, dar permanent.
 *
 * Se uita la tratamentele INCLUSIV cele sterse logic: o stergere se poate anula
 * printr-o editare venita de pe celalalt telefon (spec 15.6), iar o poza stearsa
 * intre timp n-ar mai putea reveni.
 */
@Singleton
class CuratatorPoze @Inject constructor(
    private val tratamente: TratamentDao,
    private val poze: StocarePoze,
) {

    suspend fun curata(): Int {
        val folosite = tratamente.toateInclusivSterse()
            .mapNotNull { it.pozaCale }
            .map { File(it).name }
            .toSet()

        var sterse = 0
        poze.folder.listFiles()?.forEach { fisier ->
            if (fisier.name !in folosite) {
                if (runCatching { fisier.delete() }.getOrDefault(false)) sterse++
            }
        }
        return sterse
    }
}
