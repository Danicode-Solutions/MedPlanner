package com.medplanner.data.di

import android.content.Context
import androidx.room.Room
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.TratamentDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ModulDate {

    @Provides
    @Singleton
    fun baza(@ApplicationContext context: Context): MedPlannerDatabase =
        Room.databaseBuilder(context, MedPlannerDatabase::class.java, "medplanner.db").build()

    @Provides fun persoanaDao(baza: MedPlannerDatabase): PersoanaDao = baza.persoanaDao()
    @Provides fun tratamentDao(baza: MedPlannerDatabase): TratamentDao = baza.tratamentDao()
    @Provides fun dozaDao(baza: MedPlannerDatabase): DozaDao = baza.dozaDao()
    @Provides fun miscareStocDao(baza: MedPlannerDatabase): MiscareStocDao = baza.miscareStocDao()
    @Provides fun evenimentAlarmaDao(baza: MedPlannerDatabase): EvenimentAlarmaDao = baza.evenimentAlarmaDao()
}
