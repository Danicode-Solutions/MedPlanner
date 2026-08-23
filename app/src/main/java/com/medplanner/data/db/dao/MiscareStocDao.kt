package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.MiscareStocEntity

@Dao
interface MiscareStocDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(miscare: MiscareStocEntity)

    @Query("SELECT * FROM miscari_stoc WHERE sters = 0 AND tratamentId = :tratamentId ORDER BY laData DESC")
    suspend fun aleTratamentului(tratamentId: String): List<MiscareStocEntity>

    @Query("SELECT COALESCE(SUM(delta), 0) FROM miscari_stoc WHERE sters = 0 AND tratamentId = :tratamentId")
    suspend fun soldul(tratamentId: String): Double
}
