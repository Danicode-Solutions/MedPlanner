package com.medplanner.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity

@Database(
    entities = [
        PersoanaEntity::class,
        TratamentEntity::class,
        DozaEntity::class,
        MiscareStocEntity::class,
        EvenimentAlarmaEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Convertoare::class)
abstract class MedPlannerDatabase : RoomDatabase()
