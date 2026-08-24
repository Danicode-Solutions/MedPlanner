package com.medplanner.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.medplanner.R

object Canale {
    const val ALARME = "alarme_doze"
    const val RESTANTE = "restante"
    const val STOC = "stoc"
    const val ESCALADARE = "escaladare"
}

/**
 * Creeaza canalele de notificare. Idempotenta: `createNotificationChannel`
 * peste un canal existent nu il reseteaza si nu il dubleaza.
 *
 * Canalul de alarme nu are sunet propriu — sunetul e redat de [ServiciuAlarma]
 * pe STREAM_ALARM, ca sa urmeze volumul de alarma al telefonului si sa poata fi
 * oprit dupa durata configurata.
 */
fun creeazaCanale(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)

    val alarme = NotificationChannel(
        Canale.ALARME,
        context.getString(R.string.canal_alarme),
        NotificationManager.IMPORTANCE_HIGH,
    ).apply {
        description = context.getString(R.string.canal_alarme_descriere)
        setSound(null, null)
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 500, 500, 500)
        setBypassDnd(true)
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    }

    val restante = NotificationChannel(
        Canale.RESTANTE,
        context.getString(R.string.canal_restante),
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = context.getString(R.string.canal_restante_descriere)
    }

    val stoc = NotificationChannel(
        Canale.STOC,
        context.getString(R.string.canal_stoc),
        NotificationManager.IMPORTANCE_LOW,
    ).apply {
        description = context.getString(R.string.canal_stoc_descriere)
    }

    /**
     * Importanta ridicata si sunet, dar FARA ecran plin — regula din spec,
     * sectiunea 15.8. Ecranul plin e rezervat dozelor proprii; altfel un
     * ingrijitor cu trei persoane in grija e blocat din telefon toata ziua.
     *
     * VISIBILITY_PRIVATE, nu PUBLIC: textul contine numele unei persoane si al
     * unui medicament. Alarma proprie e publica fiindca utilizatorul are nevoie
     * s-o citeasca de pe ecranul blocat; alerta despre altcineva n-are motiv sa
     * stea la vedere pe o masa.
     */
    val escaladare = NotificationChannel(
        Canale.ESCALADARE,
        context.getString(R.string.canal_escaladare),
        NotificationManager.IMPORTANCE_HIGH,
    ).apply {
        description = context.getString(R.string.canal_escaladare_descriere)
        enableVibration(true)
        lockscreenVisibility = Notification.VISIBILITY_PRIVATE
    }

    manager.createNotificationChannels(listOf(alarme, restante, stoc, escaladare))
}
