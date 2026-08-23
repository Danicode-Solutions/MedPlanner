package com.medplanner.alarm

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NotificariTest {

    private lateinit var context: Context
    private lateinit var manager: NotificationManager

    @Before
    fun pregateste() {
        context = ApplicationProvider.getApplicationContext()
        manager = context.getSystemService(NotificationManager::class.java)
        creeazaCanale(context)
    }

    @Test
    fun `cele trei canale exista dupa creare`() {
        val identificatori = manager.notificationChannels.map { it.id }
        assertThat(identificatori).containsAtLeast(Canale.ALARME, Canale.RESTANTE, Canale.STOC)
    }

    @Test
    fun `canalul de alarme are importanta maxima`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.importance).isEqualTo(NotificationManager.IMPORTANCE_HIGH)
    }

    @Test
    fun `canalul de alarme trece peste Nu deranjati`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.canBypassDnd()).isTrue()
    }

    @Test
    fun `canalul de alarme nu are sunet propriu`() {
        // Sunetul e redat de ServiciuAlarma pe STREAM_ALARM, in bucla si cu durata controlata.
        // Daca ar suna si canalul, s-ar auzi doua surse suprapuse.
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.sound).isNull()
    }

    @Test
    fun `canalul de alarme vibreaza`() {
        val canal = manager.getNotificationChannel(Canale.ALARME)
        assertThat(canal.shouldVibrate()).isTrue()
    }

    @Test
    fun `crearea canalelor este idempotenta`() {
        val inainte = manager.notificationChannels.size
        creeazaCanale(context)
        assertThat(manager.notificationChannels).hasSize(inainte)
    }
}
