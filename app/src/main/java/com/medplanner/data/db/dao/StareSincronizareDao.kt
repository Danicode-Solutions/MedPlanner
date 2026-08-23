package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.medplanner.data.db.entitate.StareSincronizareEntity

@Dao
interface StareSincronizareDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun scrie(stare: StareSincronizareEntity)

    @Query("SELECT * FROM stare_sincronizare WHERE id = :id")
    suspend fun citeste(id: String = StareSincronizareEntity.RAND_UNIC): StareSincronizareEntity?

    /** Zero inseamna „n-am citit niciodata nimic", nu „am citit tot". */
    suspend fun cursor(): Long = citeste()?.cursor ?: 0L
}
