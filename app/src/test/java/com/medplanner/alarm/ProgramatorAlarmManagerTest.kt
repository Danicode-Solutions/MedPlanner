package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.alarma.AlarmaProgramata
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class ProgramatorAlarmManagerTest {

    private lateinit var context: Context
    private lateinit var programator: ProgramatorAlarmManager

    private val moment = Instant.ofEpochMilli(1_790_000_000_000L)

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        programator = ProgramatorAlarmManager(context, StareAlarmaStocata(context))
        programator.dezarmeaza()
    }

    private fun alarmeProgramate() =
        shadowOf(context.getSystemService(AlarmManager::class.java)).scheduledAlarms

    @Test
    fun `armarea programeaza o alarma la momentul cerut`() {
        programator.armeaza(AlarmaProgramata("d1", moment))

        val alarme = alarmeProgramate()
        assertThat(alarme).hasSize(1)
        assertThat(alarme.first().triggerAtTime).isEqualTo(moment.toEpochMilli())
    }

    @Test
    fun `armarea foloseste tipul care trezeste telefonul`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        assertThat(alarmeProgramate().first().type).isEqualTo(AlarmManager.RTC_WAKEUP)
    }

    @Test
    fun `starea armata poate fi citita inapoi`() {
        val alarma = AlarmaProgramata("d1", moment)
        programator.armeaza(alarma)
        assertThat(programator.armata()).isEqualTo(alarma)
    }

    @Test
    fun `o a doua armare inlocuieste prima, nu se aduna`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        programator.armeaza(AlarmaProgramata("d2", moment.plusSeconds(3600)))

        assertThat(alarmeProgramate()).hasSize(1)
        assertThat(programator.armata()?.dozaId).isEqualTo("d2")
    }

    @Test
    fun `dezarmarea sterge si alarma si starea`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        programator.dezarmeaza()

        assertThat(alarmeProgramate()).isEmpty()
        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `starea supravietuieste recrearii obiectului`() {
        programator.armeaza(AlarmaProgramata("d1", moment))

        val altInstanta = ProgramatorAlarmManager(context, StareAlarmaStocata(context))
        assertThat(altInstanta.armata()?.dozaId).isEqualTo("d1")
    }
}
