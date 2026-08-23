package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.DispozitivEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DispozitivDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(dispozitiv: DispozitivEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(dispozitive: List<DispozitivEntity>)

    @Query("SELECT * FROM dispozitive WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): DispozitivEntity?

    @Query("SELECT * FROM dispozitive WHERE sters = 0 ORDER BY nume")
    fun toate(): Flow<List<DispozitivEntity>>

    @Query("SELECT COUNT(*) FROM dispozitive WHERE sters = 0")
    suspend fun numar(): Int

    @Query("SELECT * FROM dispozitive")
    suspend fun toateInclusivSterse(): List<DispozitivEntity>

    @Query("DELETE FROM dispozitive")
    suspend fun stergeTot()
}
