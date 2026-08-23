package com.medplanner.ui.configurare

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.medplanner.R

/**
 * Ecranele proprietare de „autostart" / „aplicatii protejate".
 *
 * Nicio permisiune Android nu acopera acest reglaj, si nu exista niciun API prin
 * care sa afli daca a fost acordat. Se poate doar deschide ecranul potrivit si
 * explica ce trebuie bifat. Este cauza numarul unu a alarmelor ratate.
 *
 * Componentele se schimba intre versiunile de interfata ale producatorilor.
 * Apelantul trebuie sa prinda ActivityNotFoundException si sa cada inapoi pe
 * [intentSetariAplicatie].
 */
object GhidAutostart {

    private val componente: Map<String, ComponentName> = mapOf(
        "xiaomi" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "redmi" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "poco" to ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
        ),
        "huawei" to ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        "honor" to ComponentName(
            "com.huawei.systemmanager",
            "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        ),
        "oppo" to ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        "realme" to ComponentName(
            "com.coloros.safecenter",
            "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        ),
        "vivo" to ComponentName(
            "com.vivo.permissionmanager",
            "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        ),
        "samsung" to ComponentName(
            "com.samsung.android.lool",
            "com.samsung.android.sm.battery.ui.BatteryActivity",
        ),
    )

    private val texte: Map<String, Int> = mapOf(
        "xiaomi" to R.string.autostart_xiaomi,
        "redmi" to R.string.autostart_xiaomi,
        "poco" to R.string.autostart_xiaomi,
        "huawei" to R.string.autostart_huawei,
        "honor" to R.string.autostart_huawei,
        "oppo" to R.string.autostart_oppo,
        "realme" to R.string.autostart_oppo,
        "vivo" to R.string.autostart_vivo,
        "samsung" to R.string.autostart_samsung,
    )

    fun intentPentru(producator: String): Intent? =
        componente[producator.lowercase()]?.let { Intent().setComponent(it) }

    fun instructiuni(producator: String): Int =
        texte[producator.lowercase()] ?: R.string.autostart_generic

    fun producatorCurent(): String = Build.MANUFACTURER.orEmpty()

    fun intentSetariAplicatie(context: Context): Intent =
        Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}"),
        )
}
