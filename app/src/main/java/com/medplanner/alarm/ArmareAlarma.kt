package com.medplanner.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.os.Build

/** Cum a ajuns armata o alarma, de la cea mai sigura la cea mai slaba. */
enum class FelArmare {
    /** `setAlarmClock`: iese complet din Doze si pune pictograma de ceas in bara de stare. */
    CEAS,

    /** `setExactAndAllowWhileIdle`: exacta, dar gatuita in Doze adanc. */
    EXACTA,

    /** `setAndAllowWhileIdle`: fara permisiune; poate intarzia cateva minute. */
    INEXACTA,
}

/**
 * Alege cea mai buna armare pe care o permite telefonul.
 *
 * De la Android 12, `setAlarmClock` si `setExactAndAllowWhileIdle` cer permisiunea
 * de alarme exacte si arunca `SecurityException` fara ea. A doua e permisa totusi
 * aplicatiilor scutite de optimizarea bateriei. Pe Android 14+, fara
 * `USE_EXACT_ALARM`, aplicatia porneste fara permisiune pana o acorda utilizatorul
 * din configurare, deci traseul fara permisiune e unul obisnuit, nu o exceptie.
 *
 * O alarma inexacta care suna cu cateva minute mai tarziu e mult mai buna decat o
 * aplicatie care se opreste la salvarea tratamentului. `poateExact` vine din
 * `canScheduleExactAlarms()`; exceptia e prinsa si cand raspunsul a fost „da”,
 * fiindca permisiunea se poate revoca intre verificare si apel.
 */
fun armeazaCatDeBine(
    poateExact: Boolean,
    ceas: () -> Unit,
    exacta: () -> Unit,
    inexacta: () -> Unit,
): FelArmare {
    if (poateExact) {
        try {
            ceas()
            return FelArmare.CEAS
        } catch (e: SecurityException) {
            // permisiunea tocmai a fost revocata: coboram o treapta
        }
    }
    return try {
        exacta()
        FelArmare.EXACTA
    } catch (e: SecurityException) {
        inexacta()
        FelArmare.INEXACTA
    }
}

/** `armeazaCatDeBine` pe un AlarmManager real, la `laMs` (RTC_WAKEUP). */
fun AlarmManager.armeazaCatDeBine(
    laMs: Long,
    operatie: PendingIntent,
    afisare: PendingIntent?,
): FelArmare = armeazaCatDeBine(
    poateExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || canScheduleExactAlarms(),
    ceas = { setAlarmClock(AlarmManager.AlarmClockInfo(laMs, afisare), operatie) },
    exacta = { setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, laMs, operatie) },
    inexacta = { setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, laMs, operatie) },
)
