package com.medplanner.alarm

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.repository.DozaRepository
import com.medplanner.domain.model.StareDoza
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.dozaRepository
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class MotorAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var motor: MotorAlarme
    private lateinit var programator: ProgramatorFals

    private val acum: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(acum)
    private val ora = 3_600L

    @Before
    fun pregateste() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        programator = ProgramatorFals()
        motor = MotorAlarme(
            doze = dozaRepository(db, ceas),
            programator = programator,
            jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas),
            ceas = ceas,
        )
    }

    @After
    fun inchide() = db.close()

    private suspend fun adaugaDoza(id: String, peste: Long, stare: StareDoza = StareDoza.IN_ASTEPTARE) {
        db.dozaDao().insereaza(
            listOf(
                DozaEntity(
                    id = id,
                    gospodarieId = "g",
                    tratamentId = "t-$id",
                    persoanaId = "p",
                    programatLa = acum.plusSeconds(peste).toEpochMilli(),
                    programatLocal = LocalDateTime.ofInstant(acum.plusSeconds(peste), ZONA_RO),
                    stare = stare,
                    amanatPanaLa = null,
                    numarAmanari = 0,
                    declansatLa = null,
                    confirmatLa = null,
                    nota = null,
                    creatLa = 0,
                    modificatLa = 0,
                    dispozitivOrigine = "d",
                    sters = false,
                    sincronizatLa = null,
                )
            )
        )
    }

    @Test
    fun `fara doze scadente nu se armeaza nimic`() = runTest {
        motor.rearmeaza("test")
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `se armeaza prima doza scadenta`() = runTest {
        adaugaDoza("tarziu", 3 * ora)
        adaugaDoza("devreme", ora)

        motor.rearmeaza("test")

        assertThat(programator.armata()?.dozaId).isEqualTo("devreme")
        assertThat(programator.armata()?.laMomentul).isEqualTo(acum.plusSeconds(ora))
    }

    @Test
    fun `re-armarea cu aceeasi tinta nu apeleaza programatorul din nou`() = runTest {
        adaugaDoza("d1", ora)

        motor.rearmeaza("prima")
        motor.rearmeaza("a doua")

        assertThat(programator.armari).hasSize(1)
    }

    @Test
    fun `disparitia dozei scadente dezarmeaza`() = runTest {
        adaugaDoza("d1", ora)
        motor.rearmeaza("test")

        db.dozaDao().stergeLogic(listOf("d1"), acum.toEpochMilli())
        motor.rearmeaza("test")

        assertThat(programator.armata()).isNull()
        assertThat(programator.dezarmari).isEqualTo(1)
    }

    @Test
    fun `o alarma pierduta de sistem se re-armeaza la urmatoarea trecere`() = runTest {
        adaugaDoza("d1", ora)
        motor.rearmeaza("test")

        programator.simuleazaPierdere()
        motor.rearmeaza("caine de paza")

        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
        assertThat(programator.armari).hasSize(2)
    }
}
