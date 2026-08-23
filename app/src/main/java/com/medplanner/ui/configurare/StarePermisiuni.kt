package com.medplanner.ui.configurare

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat

/**
 * Autostart lipseste deliberat din aceasta structura. Nu exista niciun API care
 * sa-l citeasca; a-l reprezenta ca Boolean ar insemna sa inventam o valoare.
 * Ecranul il trateaza ca pas de verificat manual, nu ca stare.
 */
data class StarePermisiuni(
    val alarmeExacte: Boolean,
    val notificari: Boolean,
    val ecranPlin: Boolean,
    val nuDeranja: Boolean,
    val scutitDeOptimizare: Boolean,
) {
    val totulEsteAcordat: Boolean
        get() = alarmeExacte && notificari && ecranPlin && nuDeranja && scutitDeOptimizare
}

fun citestePermisiuni(context: Context): StarePermisiuni {
    val alarme = context.getSystemService(AlarmManager::class.java)
    val notificari = context.getSystemService(NotificationManager::class.java)
    val energie = context.getSystemService(PowerManager::class.java)

    return StarePermisiuni(
        alarmeExacte = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarme.canScheduleExactAlarms()
        } else true,

        notificari = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true,

        ecranPlin = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            notificari.canUseFullScreenIntent()
        } else true,

        nuDeranja = notificari.isNotificationPolicyAccessGranted,

        scutitDeOptimizare = energie.isIgnoringBatteryOptimizations(context.packageName),
    )
}
