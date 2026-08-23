package com.medplanner.data.backup

import androidx.room.withTransaction
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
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

            // Gol acum, dar prezent: un backup facut azi se restaureaza fara
            // tratament special dupa ce pozele apar in faza 4.
            zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
            zip.closeEntry()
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
        val text = citesteJson(intrare) ?: return RezultatRestaurare.Nevalid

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

        // Obligatoriu, nu optional. Dozele s-au schimbat sub picioarele motorului;
        // fara asta, alarma ramane armata pe o doza care poate nu mai exista.
        servicii.laPornire("restaurare")

        return RezultatRestaurare.Reusit(
            persoane = continut.persoane.size,
            tratamente = continut.tratamente.size,
            doze = continut.doze.size,
        )
    }

    private fun citesteJson(intrare: InputStream): String? = runCatching {
        ZipInputStream(intrare).use { zip ->
            var intrareZip = zip.nextEntry
            while (intrareZip != null) {
                if (intrareZip.name == FormatBackup.NUME_JSON) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                intrareZip = zip.nextEntry
            }
        }
        null
    }.getOrNull()
}
