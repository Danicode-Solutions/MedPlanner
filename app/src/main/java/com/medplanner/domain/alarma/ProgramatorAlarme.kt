package com.medplanner.domain.alarma

/**
 * Abstractizarea peste AlarmManager.
 *
 * Exista pentru ca invariantul central sa poata fi verificat pe JVM, cu o
 * implementare falsa, dupa fiecare mutatie posibila — fara emulator si fara
 * sa astepte ore reale.
 *
 * [armata] returneaza ce crede programatorul ca e armat acum. Implementarea
 * reala combina o stare persistata cu verificarea existentei PendingIntent-ului:
 * daca sistemul a curatat alarma, starea persistata singura ar minti.
 */
interface ProgramatorAlarme {
    fun armeaza(alarma: AlarmaProgramata)
    fun dezarmeaza()
    fun armata(): AlarmaProgramata?
}
