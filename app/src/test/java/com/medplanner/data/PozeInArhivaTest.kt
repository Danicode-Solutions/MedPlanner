package com.medplanner.data

import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.alarm.JurnalAlarme
import com.medplanner.alarm.MotorAlarme
import com.medplanner.alarm.ProgramatorFals
import com.medplanner.aplicatie.ServiciiDoze
import com.medplanner.data.backup.ArhivaBackup
import com.medplanner.data.backup.ContinutBackup
import com.medplanner.data.backup.FormatBackup
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.poze.StocarePoze
import com.medplanner.data.repository.PersoanaRepository
import com.medplanner.data.repository.TratamentRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.persoana
import com.medplanner.fixturi.tratamentProgramat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Executor
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Pozele in arhiva de backup — Task 6, faza 4.
 *
 * Doua cazuri care par sa se contrazica si nu se contrazic: o arhiva care
 * CONTINE intrarea `poze/` declara ce poze are, iar restaurarea inlocuieste —
 * la fel ca la randuri. O arhiva care NU o contine deloc, scrisa inainte de
 * faza 4, nu declara nimic despre poze, iar restaurarea nu atinge pozele
 * existente.
 */
@RunWith(RobolectricTestRunner::class)
class PozeInArhivaTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var arhiva: ArhivaBackup
    private lateinit var servicii: ServiciiDoze
    private lateinit var poze: StocarePoze

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val identitate = object : IdentitateDispozitiv {
        override val dispozitivId = "disp"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        poze = StocarePoze(context)
        val doze = dozaRepository(db, ceas)
        val tratamente = TratamentRepository(db.tratamentDao(), ceas, identitate)
        val persoane = PersoanaRepository(db.persoanaDao(), ceas, identitate)
        servicii = ServiciiDoze(
            doze = doze,
            tratamente = tratamente,
            persoane = persoane,
            regenerator = RegeneratorDoze(db.tratamentDao(), db.dozaDao(), ceas, identitate),
            motor = MotorAlarme(doze, ProgramatorFals(), JurnalAlarme(db.evenimentAlarmaDao(), ceas), ceas),
            ceas = ceas,
            miscariStoc = db.miscareStocDao(),
        )
        arhiva = ArhivaBackup(
            baza = db,
            persoane = db.persoanaDao(),
            tratamente = db.tratamentDao(),
            doze = db.dozaDao(),
            miscari = db.miscareStocDao(),
            servicii = servicii,
            ceas = ceas,
            poze = poze,
        )

        persoane.salveaza(persoana(nume = "Maria"))
        servicii.salveazaTratament(
            tratamentProgramat(
                ore = listOf(LocalTime.of(8, 0)),
                dataStart = LocalDate.of(2026, 9, 1),
                stocCurent = 20.0,
            )
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun scrieArhiva(): ByteArray =
        ByteArrayOutputStream().also { arhiva.scrie(it) }.toByteArray()

    private fun intrariDin(octeti: ByteArray): List<String> {
        val nume = mutableListOf<String>()
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                nume += intrare.name
                intrare = zip.nextEntry
            }
        }
        return nume
    }

    private fun jsonDin(octeti: ByteArray): String {
        ZipInputStream(octeti.inputStream()).use { zip ->
            var intrare = zip.nextEntry
            while (intrare != null) {
                if (intrare.name == FormatBackup.NUME_JSON) {
                    return zip.readBytes().toString(Charsets.UTF_8)
                }
                intrare = zip.nextEntry
            }
        }
        return ""
    }

    /** JPEG real, generat in memorie, ca decodarea sa aiba ce decoda. */
    private fun jpeg(latime: Int, inaltime: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(latime, inaltime, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream()
            .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            .toByteArray()
    }

    /**
     * O arhiva exact cum o scria faza 2: `date.json` fara campul `pozeIncluse`,
     * si folderul `poze/` prezent, gol.
     *
     * Folderul gol conteaza aici. El era pus deliberat de faza 2, ca faza 4 sa
     * nu ceara tratament special — si tocmai de aceea prezenta lui NU poate fi
     * semnalul dupa care restaurarea decide sa stearga poze.
     */
    /** O arhiva completa, dar cu numele unei intrari ales de test. */
    private fun arhivaCuIntrarea(nume: String, continutPoza: ByteArray): ByteArray {
        val continut = ContinutBackup(
            versiuneSchema = FormatBackup.VERSIUNE_CURENTA,
            creatLa = start.toEpochMilli(),
            persoane = emptyList(),
            tratamente = emptyList(),
            doze = emptyList(),
            miscariStoc = emptyList(),
            pozeIncluse = true,
        )
        return ByteArrayOutputStream().also { iesire ->
            ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(ZipEntry(FormatBackup.NUME_JSON))
                zip.write(FormatBackup.codeaza(continut).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry(nume))
                zip.write(continutPoza)
                zip.closeEntry()
            }
        }.toByteArray()
    }

    private fun arhivaDinFaza2(): ByteArray {
        val continut = ContinutBackup(
            versiuneSchema = FormatBackup.VERSIUNE_CURENTA,
            creatLa = start.toEpochMilli(),
            persoane = emptyList(),
            tratamente = emptyList(),
            doze = emptyList(),
            miscariStoc = emptyList(),
            pozeIncluse = false,
        )
        return ByteArrayOutputStream().also { iesire ->
            ZipOutputStream(iesire).use { zip ->
                zip.putNextEntry(ZipEntry(FormatBackup.NUME_JSON))
                zip.write(FormatBackup.codeaza(continut).toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                zip.putNextEntry(ZipEntry(FormatBackup.FOLDER_POZE))
                zip.closeEntry()
            }
        }.toByteArray()
    }

    @Test
    fun `pozele intra in arhiva`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!

        val nume = intrariDin(scrieArhiva())

        assertThat(nume).contains(cale)
    }

    @Test
    fun `restaurarea aduce pozele inapoi`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        val octeti = scrieArhiva()
        poze.sterge(cale)
        assertThat(poze.exista(cale)).isFalse()

        arhiva.restaureaza(octeti.inputStream())

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `restaurarea sterge pozele care nu sunt in arhiva`() = runTest {
        val octeti = scrieArhiva() // arhiva goala de poze
        val intrusa = poze.salveaza(jpeg(400, 300).inputStream())!!

        arhiva.restaureaza(octeti.inputStream())

        // Restaurarea inlocuieste, nu fuzioneaza — aceeasi regula ca la randuri.
        // O poza ramasa in urma ar fi un fisier fara niciun tratament care s-o
        // refere, adica gunoi pe care nimeni nu l-ar gasi vreodata.
        assertThat(poze.exista(intrusa)).isFalse()
    }

    @Test
    fun `o arhiva din faza 2 nu sterge pozele facute intre timp`() = runTest {
        // Cazul concret: cineva restaureaza un backup facut inainte de
        // actualizarea cu poze, avand intre timp pozele cutiilor. Arhiva nu stie
        // nimic despre ele si nu are voie sa le stearga.
        //
        // Testul asta a acoperit multa vreme altceva decat credea: construia o
        // arhiva fara folderul poze/, care nu semana cu nicio arhiva reala,
        // fiindca faza 2 il scria intotdeauna.
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!

        arhiva.restaureaza(arhivaDinFaza2().inputStream())

        assertThat(poze.exista(cale)).isTrue()
    }

    @Test
    fun `o intrare de arhiva care iese din folder ateriezeaza inauntru`() = runTest {
        // Zip Slip. Restaurarea e singurul loc din aplicatie unde o cale venita
        // din afara chiar SCRIE pe disc — o intrare `../../databases/x` ar
        // suprascrie baza de date daca s-ar concatena naiv.
        val ostila = arhivaCuIntrarea("../../fugit.jpg", jpeg(80, 60))

        arhiva.restaureaza(ostila.inputStream())

        val inFolder = File(poze.folder, "fugit.jpg")
        val inAfara = File(poze.folder.parentFile?.parentFile, "fugit.jpg")
        assertThat(inAfara.exists()).isFalse()
        assertThat(inFolder.exists()).isTrue()
    }

    @Test
    fun `poza restaurata are exact octetii din arhiva`() = runTest {
        val cale = poze.salveaza(jpeg(400, 300).inputStream())!!
        val original = poze.fisier(cale).readBytes()
        val octeti = scrieArhiva()
        poze.sterge(cale)

        arhiva.restaureaza(octeti.inputStream())

        // `exista` singur ar trece si pentru un fisier gol sau trunchiat.
        assertThat(poze.fisier(cale).readBytes()).isEqualTo(original)
    }

    @Test
    fun `arhiva scrisa azi declara ca include pozele`() = runTest {
        val json = jsonDin(scrieArhiva())

        // Semnalul sta in JSON, nu in structura zip-ului. Daca dispare de aici,
        // restaurarile viitoare inceteaza tacut sa mai inlocuiasca pozele.
        assertThat(json).contains("\"pozeIncluse\":true")
    }
}
