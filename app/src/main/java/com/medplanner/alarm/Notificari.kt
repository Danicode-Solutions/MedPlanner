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

    manager.createNotificationChannels(listOf(alarme, restante, stoc))
}
