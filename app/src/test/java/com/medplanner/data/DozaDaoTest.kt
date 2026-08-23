package com.medplanner.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.StareDoza
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class DozaDaoTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var dao: DozaDao

    private val acum = 1_790_000_000_000L
    private val ora = 3_600_000L

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.dozaDao()
    }

    @After
    fun inchide() {
        db.close()
    }

    private fun entitate(
        id: String,
        programatLa: Long,
        stare: StareDoza = StareDoza.IN_ASTEPTARE,
        amanatPanaLa: Long? = null,
        declansatLa: Long? = null,
        tratamentId: String = "tr-1",
    ) = DozaEntity(
        id = id,
        gospodarieId = "gosp",
        tratamentId = tratamentId,
        persoanaId = "pers",
        programatLa = programatLa,
        programatLocal = LocalDateTime.of(2026, 9, 10, 8, 0),
        stare = stare,
        amanatPanaLa = amanatPanaLa,
        numarAmanari = 0,
        declansatLa = declansatLa,
        confirmatLa = null,
        nota = null,
        creatLa = 0L,
        modificatLa = 0L,
        dispozitivOrigine = "disp",
        sters = false,
        sincronizatLa = null,
    )

    @Test
    fun `o doza inserata poate fi citita dupa id`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        assertThat(dao.dupaId("d1")?.id).isEqualTo("d1")
    }

    @Test
    fun `urmatoarea scadenta este cea mai apropiata doza in asteptare`() = runTest {
        dao.insereaza(
            listOf(
                entitate("tarziu", acum + 3 * ora),
                entitate("devreme", acum + ora),
                entitate("mediu", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("devreme")
    }

    @Test
    fun `dozele confirmate sunt ignorate de urmatoarea scadenta`() = runTest {
        dao.insereaza(
            listOf(
                entitate("luata", acum + ora, stare = StareDoza.LUATA),
                entitate("asteptare", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("asteptare")
    }

    @Test
    fun `amanarea muta doza in coada ordinii`() = runTest {
        dao.insereaza(
            listOf(
                entitate("amanata", acum + ora, amanatPanaLa = acum + 5 * ora),
                entitate("normala", acum + 2 * ora),
            )
        )
        assertThat(dao.urmatoareaScadenta(acum)?.id).isEqualTo("normala")
    }

    @Test
    fun `dozele din trecut nu apar ca urmatoarea scadenta`() = runTest {
        dao.insereaza(listOf(entitate("restanta", acum - ora)))
        assertThat(dao.urmatoareaScadenta(acum)).isNull()
    }

    @Test
    fun `dozele ratate si nedeclansate sunt raportate cainelui de paza`() = runTest {
        dao.insereaza(
            listOf(
                entitate("ratata", acum - 2 * ora),
                entitate("sunata", acum - ora, declansatLa = acum - ora),
                entitate("viitoare", acum + ora),
            )
        )
        assertThat(dao.ratateNedeclansate(acum).map { it.id }).containsExactly("ratata")
    }

    @Test
    fun `stergerea logica ascunde doza din interogari`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        dao.stergeLogic(listOf("d1"), acum)

        assertThat(dao.dupaId("d1")).isNull()
        assertThat(dao.urmatoareaScadenta(acum)).isNull()
        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(1)
    }

    @Test
    fun `aceeasi ora pentru acelasi tratament nu produce randuri duplicate`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora)))
        dao.insereaza(listOf(entitate("d2", acum + ora)))

        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(1)
    }

    @Test
    fun `acelasi moment pentru tratamente diferite este permis`() = runTest {
        dao.insereaza(listOf(entitate("d1", acum + ora, tratamentId = "tr-1")))
        dao.insereaza(listOf(entitate("d2", acum + ora, tratamentId = "tr-2")))

        assertThat(dao.numarTotalInclusivSterse()).isEqualTo(2)
    }
}
