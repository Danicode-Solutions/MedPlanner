package com.medplanner.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MIGRARE_1_2
import com.medplanner.data.db.MedPlannerDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * O migrare e locul unde se pierd date medicale.
 *
 * Testul scrie o persoana in schema veche, migreaza, si verifica ca e acolo
 * dupa. Fara el, „am adaugat doar niste tabele noi" e o presupunere, nu un fapt.
 */
@RunWith(RobolectricTestRunner::class)
class MigrareBazaTest {

    private val numeBaza = "test-migrare.db"

    @get:Rule
    val ajutor = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        MedPlannerDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun `datele existente supravietuiesc migrarii de la 1 la 2`() {
        ajutor.createDatabase(numeBaza, 1).use { veche ->
            veche.execSQL(
                """
                INSERT INTO persoane (id, gospodarieId, nume, dataNasterii, culoare, initiala,
                    note, medicNume, medicTelefon, activa, dispozitivProprietarId,
                    escaladareMinute, creatLa, modificatLa, dispozitivOrigine, sters, sincronizatLa)
                VALUES ('p1', 'g1', 'Maria', NULL, -16777216, 'M', '', NULL, NULL, 1, NULL,
                    NULL, 1, 2, 'd1', 0, NULL)
                """.trimIndent()
            )
        }

        val noua = ajutor.runMigrationsAndValidate(numeBaza, 2, true, MIGRARE_1_2)

        noua.query("SELECT nume FROM persoane WHERE id = 'p1'").use { cursor ->
            assertThat(cursor.moveToFirst()).isTrue()
            assertThat(cursor.getString(0)).isEqualTo("Maria")
        }
    }

    @Test
    fun `tabelele noi exista dupa migrare`() {
        ajutor.createDatabase(numeBaza, 1).close()

        val noua = ajutor.runMigrationsAndValidate(numeBaza, 2, true, MIGRARE_1_2)

        listOf("gospodarii", "dispozitive", "stare_sincronizare").forEach { tabela ->
            noua.query(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(tabela),
            ).use { cursor ->
                assertThat(cursor.moveToFirst()).isTrue()
            }
        }
    }
}
