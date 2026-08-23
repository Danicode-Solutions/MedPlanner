package com.medplanner.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.dao.EvenimentAlarmaDao
import com.medplanner.data.db.dao.GospodarieDao
import com.medplanner.data.db.dao.MiscareStocDao
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.db.dao.StareSincronizareDao
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.GospodarieEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.StareSincronizareEntity
import com.medplanner.data.db.entitate.TratamentEntity

@Database(
    entities = [
        PersoanaEntity::class,
        TratamentEntity::class,
        DozaEntity::class,
        MiscareStocEntity::class,
        EvenimentAlarmaEntity::class,
        GospodarieEntity::class,
        DispozitivEntity::class,
        StareSincronizareEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Convertoare::class)
abstract class MedPlannerDatabase : RoomDatabase() {
    abstract fun persoanaDao(): PersoanaDao
    abstract fun tratamentDao(): TratamentDao
    abstract fun dozaDao(): DozaDao
    abstract fun miscareStocDao(): MiscareStocDao
    abstract fun evenimentAlarmaDao(): EvenimentAlarmaDao
    abstract fun gospodarieDao(): GospodarieDao
    abstract fun dispozitivDao(): DispozitivDao
    abstract fun stareSincronizareDao(): StareSincronizareDao
}
