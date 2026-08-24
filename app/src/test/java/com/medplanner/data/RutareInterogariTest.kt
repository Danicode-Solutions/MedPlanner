package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.repository.DozaRepository
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import com.medplanner.fixturi.dispozitiv
import com.medplanner.fixturi.dozaEntity
import com.medplanner.fixturi.persoanaEntity
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime
import java.util.concurrent.Executor

@RunWith(RobolectricTestRunner::class)
class RutareInterogariTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var doze: DozaRepository

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 6, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    private val eu = object : IdentitateDispozitiv {
        override val dispozitivId = "telefonul-meu"
        override val gospodarieId = "gosp"
    }

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val direct = Executor { it.run() }
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(direct)
            .setTransactionExecutor(direct)
            .build()

        doze = DozaRepository(db.dozaDao(), ceas, db.dispozitivDao(), eu)
    }

    @After
    fun inchide() = db.close()

    private suspend fun persoanaCuDoza(
        persoanaId: String,
        proprietar: String?,
        dozaId: String,
        pesteSecunde: Long = 3600,
        sters: Boolean = false,
    ) {
        db.persoanaDao().insereaza(
            persoanaEntity(id = persoanaId, modificatLa = 1L, sincronizatLa = null, sters = sters)
                .copy(dispozitivProprietarId = proprietar)
        )
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = dozaId,
                    tratamentId = "tr-$dozaId",
                    persoanaId = persoanaId,
                    programatLa = start.plusSeconds(pesteSecunde).toEpochMilli(),
                )
            )
        )
    }

    @Test
    fun `un singur dispozitiv armeaza si pentru persoanele altcuiva`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `cu doua dispozitive nu armez pentru persoana altcuiva`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()).isNull()
    }

    @Test
    fun `cu doua dispozitive armez pentru persoana mea`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        persoanaCuDoza("pers-mea", proprietar = "telefonul-meu", dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `o persoana fara proprietar suna pe toate telefoanele`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        persoanaCuDoza("pers-nimanui", proprietar = null, dozaId = "d1")

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d1")
    }

    @Test
    fun `alegerea sare peste doza altcuiva si o ia pe a mea, chiar daca e mai tarzie`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        persoanaCuDoza("pers-strain", proprietar = "alt-telefon", dozaId = "d-strain", pesteSecunde = 3600)
        persoanaCuDoza("pers-mea", proprietar = "telefonul-meu", dozaId = "d-mea", pesteSecunde = 7200)

        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d-mea")
    }

    @Test
    fun `o doza a carei persoana lipseste din baza tot suna`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        db.dozaDao().insereaza(
            listOf(
                dozaEntity(
                    id = "d-orfana",
                    tratamentId = "tr-o",
                    persoanaId = "persoana-necunoscuta",
                    programatLa = start.plusSeconds(3600).toEpochMilli(),
                )
            )
        )

        // Replicarea poate aduce dozele inaintea persoanei. O doza orfana care
        // tace e o pastila neluata; una care suna e cel mult o alarma in plus.
        assertThat(doze.urmatoareaScadenta()?.id).isEqualTo("d-orfana")
    }

    @Test
    fun `o doza a unei persoane sterse logic nu mai suna`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        persoanaCuDoza("pers-stearsa", proprietar = null, dozaId = "d1", sters = true)

        // Absenta si stergerea sunt lucruri diferite: prima inseamna „nu stiu",
        // a doua inseamna „stiu ca nu mai e".
        assertThat(doze.urmatoareaScadenta()).isNull()
    }

    @Test
    fun `cainele de paza vede numai restantele mele`() = runTest {
        db.dispozitivDao().insereaza(dispozitiv("telefonul-meu"))
        db.dispozitivDao().insereaza(dispozitiv("alt-telefon"))
        persoanaCuDoza(
            "pers-strain",
            proprietar = "alt-telefon",
            dozaId = "d-strain",
            pesteSecunde = -3600,
        )

        // Filtrul trebuie sa fie in interogare, nu in MotorAlarme: altfel paza,
        // care citeste direct, ar suna dozele altcuiva la 30 de minute dupa.
        assertThat(doze.ratateNedeclansate()).isEmpty()
    }
}
