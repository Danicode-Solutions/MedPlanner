package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.GospodarieEntity

@Dao
interface GospodarieDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(gospodarie: GospodarieEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(gospodarii: List<GospodarieEntity>)

    @Query("SELECT * FROM gospodarii WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): GospodarieEntity?

    @Query("SELECT * FROM gospodarii")
    suspend fun toateInclusivSterse(): List<GospodarieEntity>

    @Query("DELETE FROM gospodarii")
    suspend fun stergeTot()
}
