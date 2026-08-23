package com.medplanner.data.di

import com.medplanner.data.CeasSistem
import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.IdentitateDispozitivPref
import com.medplanner.alarm.ProgramatorAlarmManager
import com.medplanner.domain.Ceas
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
}
