package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.PersoanaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersoanaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(persoana: PersoanaEntity)

    @Update
    suspend fun actualizeaza(persoana: PersoanaEntity)

    @Query("SELECT * FROM persoane WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): PersoanaEntity?

    @Query("SELECT * FROM persoane WHERE id = :id AND sters = 0")
    fun dupaIdFlow(id: String): Flow<PersoanaEntity?>

    @Query("SELECT * FROM persoane WHERE sters = 0 AND activa = 1 ORDER BY nume")
    fun active(): Flow<List<PersoanaEntity>>

    @Query("SELECT * FROM persoane WHERE sters = 0 ORDER BY activa DESC, nume")
    fun toate(): Flow<List<PersoanaEntity>>

    @Query("UPDATE persoane SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id = :id")
    suspend fun stergeLogic(id: String, acum: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(persoane: List<PersoanaEntity>)

    /** Pentru backup: si randurile sterse logic. `sters = 1` e stare, nu absenta. */
    @Query("SELECT * FROM persoane")
    suspend fun toateInclusivSterse(): List<PersoanaEntity>

    /** Numai pentru restaurare, sub tranzactie. */
    @Query("DELETE FROM persoane")
    suspend fun stergeTot()
}
