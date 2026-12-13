package com.medplanner.data.di

import com.medplanner.data.CeasSistem
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.IdentitateDispozitivPref
import com.medplanner.alarm.ProgramatorAlarmManager
import com.medplanner.alarm.ProgramatorVegheAlarmManager
import com.medplanner.domain.alarma.ProgramatorVeghe
import com.medplanner.data.sincronizare.CerereSincronizare
import com.medplanner.data.sincronizare.CerereSincronizareWorkManager
import com.medplanner.data.sincronizare.TransportNeconfigurat
import com.medplanner.data.sincronizare.TransportSincronizare
import com.medplanner.domain.Ceas
import com.medplanner.donatii.ClientPlay
import com.medplanner.donatii.ClientPlayGoogle
import com.medplanner.domain.alarma.ProgramatorAlarme
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class ModulLegaturi {

    @Binds
    abstract fun ceas(implementare: CeasSistem): Ceas

    @Binds
    @Singleton
    abstract fun identitate(implementare: IdentitateDispozitivPref): IdentitateDispozitiv

    @Binds
    @Singleton
    abstract fun programatorAlarme(implementare: ProgramatorAlarmManager): ProgramatorAlarme

    @Binds
    @Singleton
    abstract fun cerereSincronizare(
        implementare: CerereSincronizareWorkManager,
    ): CerereSincronizare

    /**
     * Pana in faza 3C nu exista unde sa se trimita. Legatura se schimba acolo
     * cu adaptorul Firestore; nimic altceva nu se atinge.
     */
    @Binds
    @Singleton
    abstract fun transportSincronizare(
        implementare: TransportNeconfigurat,
    ): TransportSincronizare

    @Binds
    @Singleton
    abstract fun programatorVeghe(
        implementare: ProgramatorVegheAlarmManager,
    ): ProgramatorVeghe

    @Binds
    @Singleton
    abstract fun clientPlay(implementare: ClientPlayGoogle): ClientPlay
}
