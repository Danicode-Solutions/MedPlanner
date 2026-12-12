package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.TipEvenimentAlarma
import com.medplanner.fixturi.CeasFix
import com.medplanner.fixturi.ZONA_RO
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
class AutoTestAlarmeTest {

    private lateinit var db: MedPlannerDatabase
    private lateinit var context: Context
    private lateinit var autoTest: AutoTestAlarme
    private lateinit var jurnal: JurnalAlarme

    private val start: Instant = LocalDateTime.of(2026, 9, 1, 12, 0).atZone(ZONA_RO).toInstant()
    private val ceas = CeasFix(start)

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MedPlannerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        jurnal = JurnalAlarme(db.evenimentAlarmaDao(), ceas)
        autoTest = AutoTestAlarme(context, jurnal, ceas)
    }

    @After
    fun inchide() = db.close()

    private fun alarmeProgramate() =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test
    fun `auto-testul programeaza doua probe`() {
        autoTest.porneste()
        assertThat(alarmeProgramate()).hasSize(2)
    }

    @Test
    fun `prima proba e peste un minut, a doua peste un sfert de ora`() {
        autoTest.porneste()

        val momente = alarmeProgramate().map { it.triggerAtTime }.sorted()
        assertThat(momente[0]).isEqualTo(start.plusSeconds(60).toEpochMilli())
        assertThat(momente[1]).isEqualTo(start.plusSeconds(900).toEpochMilli())
    }

    @Test
    fun `probele nu murdaresc statisticile reale`() = runTest {
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, "d1", start, "ReceptorAlarma")
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, null, start, SURSA_AUTOTEST)

        assertThat(jurnal.rezumat(Duration.ofDays(1)).declansate).isEqualTo(1)
    }

    @Test
    fun `rezultatele probelor se pot citi separat`() = runTest {
        ceas.avanseaza(65)
        jurnal.inregistreaza(TipEvenimentAlarma.DECLANSATA, null, start.plusSeconds(60), SURSA_AUTOTEST)

        val rezultate = autoTest.rezultate()
        assertThat(rezultate).hasSize(1)
        assertThat(rezultate.single().intarziereMs).isEqualTo(5_000L)
    }

    @Test
    fun `o a doua pornire inlocuieste probele, nu le aduna`() {
        autoTest.porneste()
        autoTest.porneste()
        assertThat(alarmeProgramate()).hasSize(2)
    }

    // Butonul de auto-test e pe ecranul de configurare, deci poate fi apasat
    // inainte ca utilizatorul sa fi dat permisiunea de alarme exacte.
    @Test
    fun `fara permisiunea de alarme exacte, auto-testul nu arunca si programeaza ambele probe`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        try {
            autoTest.porneste()

            val momente = alarmeProgramate().map { it.triggerAtTime }.sorted()
            assertThat(momente).containsExactly(
                start.plusSeconds(60).toEpochMilli(),
                start.plusSeconds(900).toEpochMilli(),
            ).inOrder()
        } finally {
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
        }
    }
}
