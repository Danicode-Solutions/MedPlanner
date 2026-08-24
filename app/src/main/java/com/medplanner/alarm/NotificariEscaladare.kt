package com.medplanner.alarm

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.medplanner.R
import com.medplanner.ui.ActivitatePrincipala

/**
 * Notificare, nu ecran plin, nu serviciu in prim-plan.
 *
 * `dozaId.hashCode()` ca id: doua persoane care n-au confirmat la aceeasi ora
 * produc doua notificari, nu una care o inlocuieste pe alta.
 */
fun afiseazaEscaladare(context: Context, alerta: AlertaEscaladare) {
    val notificare = NotificationCompat.Builder(context, Canale.ESCALADARE)
        .setSmallIcon(android.R.drawable.ic_dialog_alert)
        .setContentTitle(context.getString(R.string.escaladare_titlu))
        .setContentText(alerta.text)
        .setStyle(NotificationCompat.BigTextStyle().bigText(alerta.text))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setAutoCancel(true)
        .setContentIntent(
            PendingIntent.getActivity(
                context,
                alerta.dozaId.hashCode(),
                Intent(context, ActivitatePrincipala::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .build()

    // runCatching: fara permisiunea de notificari, `notify` arunca. O alerta
    // pierduta nu are voie sa darame receptorul si sa opreasca re-armarea.
    runCatching {
        NotificationManagerCompat.from(context).notify(alerta.dozaId.hashCode(), notificare)
    }
}
