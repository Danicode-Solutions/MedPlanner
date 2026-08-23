package com.medplanner.data.backup

import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.domain.Ceas
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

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
}
