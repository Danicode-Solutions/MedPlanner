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
        )

        ZipOutputStream(iesire).use { zip ->
            zip.putNextEntry(ZipEntry(FormatBackup.NUME_JSON))
            zip.write(FormatBackup.codeaza(continut).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // Prezenta acestei intrari, nu numarul de poze gasite, e semnalul pe
            // care restaurarea il foloseste ca sa decida daca sterge pozele
            // locale neregasite in arhiva (vezi ContinutArhiva.declaraPoze).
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
        // Doar cand arhiva DECLARA poze (contine intrarea FOLDER_POZE): o arhiva
        // veche, scrisa inainte de faza 4, nu stie nimic despre poze si nu are
        // voie sa le stearga pe cele existente — utilizatorul restaureaza date,
        // nu renunta la poze.
        if (arhivaCitita.declaraPoze) {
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
        /**
         * Fals pentru arhivele scrise inainte de faza 4. Ele nu contin intrarea
         * FOLDER_POZE, deci nu declara nimic despre poze, iar restaurarea nu are
         * voie sa le stearga pe cele existente.
         */
        val declaraPoze: Boolean,
    )

    private fun citesteArhiva(intrare: InputStream): ContinutArhiva = runCatching {
        var json: String? = null
        val pozeGasite = mutableMapOf<String, ByteArray>()
        var declaraPoze = false

        ZipInputStream(intrare).use { zip ->
            var intrareZip = zip.nextEntry
            while (intrareZip != null) {
                when (intrareZip.name) {
                    FormatBackup.NUME_JSON -> json = zip.readBytes().toString(Charsets.UTF_8)
                    FormatBackup.FOLDER_POZE -> declaraPoze = true
                    else -> if (!intrareZip.isDirectory) pozeGasite[intrareZip.name] = zip.readBytes()
                }
                intrareZip = zip.nextEntry
            }
        }

        ContinutArhiva(json = json, poze = pozeGasite, declaraPoze = declaraPoze)
    }.getOrElse { ContinutArhiva(json = null, poze = emptyMap(), declaraPoze = false) }
}
