package com.medplanner.data.backup

import androidx.room.withTransaction
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.poze.StocarePoze
import com.medplanner.domain.Ceas
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

sealed interface RezultatRestaurare {
    data class Reusit(val persoane: Int, val tratamente: Int, val doze: Int) : RezultatRestaurare
    data class PreaNou(val versiuneGasita: Int) : RezultatRestaurare
    data object Nevalid : RezultatRestaurare
}

/**
 * Scrie si citeste arhiva `.zip`.
 *
 * Fluxurile vin de la Storage Access Framework, deci clasa nu stie nimic despre
 * unde ajunge fisierul — decizia aia e a utilizatorului, in dialogul de sistem.
 */
@Singleton
class ArhivaBackup @Inject constructor(
    private val baza: MedPlannerDatabase,
    private val persoane: PersoanaDao,
    private val tratamente: TratamentDao,
    private val doze: DozaDao,
    private val miscari: MiscareStocDao,
    private val servicii: ServiciiDoze,
    private val ceas: Ceas,
    private val poze: StocarePoze,
) {

    suspend fun scrie(iesire: OutputStream) {
        val continut = ContinutBackup(
            versiuneSchema = FormatBackup.VERSIUNE_CURENTA,
            creatLa = ceas.acum().toEpochMilli(),
            persoane = persoane.toateInclusivSterse(),
            tratamente = tratamente.toateInclusivSterse(),
            doze = doze.toateInclusivSterse(),
            miscariStoc = miscari.toateInclusivSterse(),
            pozeIncluse = true,
        )

        ZipOutputStream(iesire).use { zip ->
            zip.putNextEntry(ZipEntry(FormatBackup.NUME_JSON))
            zip.write(FormatBackup.codeaza(continut).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // Pastrat pentru compatibilitate: arhivele scrise de faza 2 il aveau,
            // gol. NU e semnalul dupa care se ghideaza restaurarea — tocmai
            // fiindca il aveau si ele. Semnalul e `pozeIncluse` din JSON.
            zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
            zip.closeEntry()

            poze.toateCaile().forEach { cale ->
                val fisier = poze.fisier(cale)
                if (!fisier.exists()) return@forEach
                zip.putNextEntry(ZipEntry(cale))
                fisier.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /**
     * Inlocuieste tot continutul, intr-o singura tranzactie.
     *
     * Stergerea e fizica — al doilea si ultimul loc din proiect unde se sterge
     * fizic, dupa curatarea jurnalului. Aici e corect: o restaurare care ar
     * marca vechile randuri `sters = 1` ar lasa in baza doua generatii de date
     * si ar face orice sincronizare viitoare de nedescurcat.
     */
    suspend fun restaureaza(intrare: InputStream): RezultatRestaurare {
        val arhivaCitita = citesteArhiva(intrare)
        val text = arhivaCitita.json ?: return RezultatRestaurare.Nevalid

        val continut = when (val rezultat = FormatBackup.decodeaza(text)) {
            is RezultatCitire.Bun -> rezultat.continut
            is RezultatCitire.PreaNou -> return RezultatRestaurare.PreaNou(rezultat.versiuneGasita)
            RezultatCitire.Nevalid -> return RezultatRestaurare.Nevalid
        }

        baza.withTransaction {
            doze.stergeTot()
            miscari.stergeTot()
            tratamente.stergeTot()
            persoane.stergeTot()

            persoane.insereazaToate(continut.persoane)
            tratamente.insereazaToate(continut.tratamente)
            doze.insereaza(continut.doze)
            miscari.insereazaToate(continut.miscariStoc)
        }

        // In afara tranzactiei de mai sus — fisierele nu participa la ea. Ordinea
        // e deliberata: intai randurile, apoi fisierele. O restaurare intrerupta
        // intre ele lasa tratamente cu poze lipsa — neplacut, dar recuperabil;
        // ordinea inversa ar lasa fisiere fara nimic care sa le refere, adica
        // gunoi invizibil.
        //
        // Doar cand arhiva declara ca descrie complet pozele. O arhiva scrisa
        // inainte de faza 4 nu stie nimic despre ele si nu are voie sa le
        // stearga — utilizatorul restaureaza date, nu renunta la poze.
        if (continut.pozeIncluse) {
            poze.folder.listFiles()?.forEach { it.delete() }
            arhivaCitita.poze.forEach { (cale, octeti) ->
                runCatching { poze.fisier(cale).writeBytes(octeti) }
            }
        }

        // Obligatoriu, nu optional. Dozele s-au schimbat sub picioarele motorului;
        // fara asta, alarma ramane armata pe o doza care poate nu mai exista.
        servicii.laPornire("restaurare")

        return RezultatRestaurare.Reusit(
            persoane = continut.persoane.size,
            tratamente = continut.tratamente.size,
            doze = continut.doze.size,
        )
    }

    /** Ce s-a citit dintr-o arhiva `.zip`, inainte de decodarea JSON-ului. */
    private data class ContinutArhiva(
        val json: String?,
        val poze: Map<String, ByteArray>,
    )

    private fun citesteArhiva(intrare: InputStream): ContinutArhiva = runCatching {
        var json: String? = null
        val pozeGasite = mutableMapOf<String, ByteArray>()

        ZipInputStream(intrare).use { zip ->
            var intrareZip = zip.nextEntry
            while (intrareZip != null) {
                val nume = intrareZip.name
                when {
                    nume == FormatBackup.NUME_JSON ->
                        json = zip.readBytes().toString(Charsets.UTF_8)

                    intrareZip.isDirectory -> Unit

                    // Plafon per intrare: o arhiva corupta sau ostila cu o poza
                    // de un gigaoctet nu are voie sa omoare procesul in mijlocul
                    // restaurarii. O poza reala e sub 200 KB dupa redimensionare.
                    intrareZip.size > MAXIM_OCTETI_POZA -> Unit

                    else -> pozeGasite[nume] = zip.readBytes()
                }
                intrareZip = zip.nextEntry
            }
        }

        ContinutArhiva(json = json, poze = pozeGasite)
    }.getOrElse { ContinutArhiva(json = null, poze = emptyMap()) }

    private companion object {
        const val MAXIM_OCTETI_POZA = 5L * 1024 * 1024
    }
}
