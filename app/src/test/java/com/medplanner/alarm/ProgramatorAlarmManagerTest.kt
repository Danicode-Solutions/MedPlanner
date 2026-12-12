package com.medplanner.alarm

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.domain.alarma.AlarmaProgramata
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
class ProgramatorAlarmManagerTest {

    private lateinit var context: Context
    private lateinit var programator: ProgramatorAlarmManager

    private val moment = Instant.ofEpochMilli(1_790_000_000_000L)

    @Before
    fun pregateste() {
        // In Robolectric permisiunea de alarme exacte e implicit oprita.
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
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

    // Pe Android 14+, fara USE_EXACT_ALARM, aplicatia porneste fara permisiunea de
    // alarme exacte pana o acorda utilizatorul din configurare. Atunci si
    // setAlarmClock, si setExactAndAllowWhileIdle arunca SecurityException.
    // Robolectric nu arunca; coborarea dupa o exceptie e verificata in
    // ArmareAlarmaTest, aici doar ca traseul ajunge la o alarma.
    @Test
    fun `fara permisiunea de alarme exacte, armarea nu arunca si alarma ramane la momentul cerut`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        programator.armeaza(AlarmaProgramata("d1", moment))

        val alarma = alarmeProgramate().single()
        assertThat(alarma.triggerAtTime).isEqualTo(moment.toEpochMilli())
        assertThat(alarma.type).isEqualTo(AlarmManager.RTC_WAKEUP)
        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
    }

    // Doar alarma de ceas are intent de afisare (pictograma de ceas din bara de stare).
    @Test
    fun `cu permisiunea de alarme exacte, alarma e de tip ceas`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        assertThat(alarmeProgramate().single().showIntent).isNotNull()
    }

    @Test
    fun `fara permisiunea de alarme exacte, alarma nu e de tip ceas`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        programator.armeaza(AlarmaProgramata("d1", moment))
        assertThat(alarmeProgramate().single().showIntent).isNull()
    }

    @Test
    fun `alarma armata cu permisiune se considera pierduta dupa revocarea permisiunii`() {
        programator.armeaza(AlarmaProgramata("d1", moment))

        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `alarma armata fara permisiune ramane armata cand permisiunea tot lipseste`() {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        programator.armeaza(AlarmaProgramata("d1", moment))

        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
    }

    // Versiunea 0.2.0 nu salva cheia „cu_permisiune” si armeaza mereu alarma de ceas.
    @Test
    fun `starea salvata de versiunea veche se considera pierduta fara permisiune`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        context.getSharedPreferences("alarma", Context.MODE_PRIVATE)
            .edit().remove("cu_permisiune").commit()

        ShadowAlarmManager.setCanScheduleExactAlarms(false)

        assertThat(programator.armata()).isNull()
    }

    @Test
    fun `starea salvata de versiunea veche ramane armata cu permisiune`() {
        programator.armeaza(AlarmaProgramata("d1", moment))
        context.getSharedPreferences("alarma", Context.MODE_PRIVATE)
            .edit().remove("cu_permisiune").commit()

        assertThat(programator.armata()?.dozaId).isEqualTo("d1")
    }

    @After
    fun refaPermisiunea() = ShadowAlarmManager.setCanScheduleExactAlarms(true)
}
