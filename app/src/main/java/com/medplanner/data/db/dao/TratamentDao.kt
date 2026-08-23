package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.TratamentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TratamentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(tratament: TratamentEntity)

    @Update
    suspend fun actualizeaza(tratament: TratamentEntity)

    @Query("SELECT * FROM tratamente WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): TratamentEntity?

    /**
     * Include si randurile sterse logic. Necesar la regenerare: dupa stergerea
     * unui tratament, dozele lui viitoare trebuie sterse, iar pentru asta
     * regeneratorul are nevoie sa vada tratamentul, nu sa primeasca null.
     */
    @Query("SELECT * FROM tratamente WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): TratamentEntity?

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND activ = 1")
    suspend fun toateActive(): List<TratamentEntity>

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND activ = 1 ORDER BY denumire")
    fun activeFlow(): Flow<List<TratamentEntity>>

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND persoanaId = :persoanaId ORDER BY activ DESC, denumire")
    fun alePersoanei(persoanaId: String): Flow<List<TratamentEntity>>

    @Query("SELECT * FROM tratamente WHERE sters = 0 AND persoanaId = :persoanaId")
    suspend fun alePersoaneiAcum(persoanaId: String): List<TratamentEntity>

    @Query("UPDATE tratamente SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id = :id")
    suspend fun stergeLogic(id: String, acum: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(tratamente: List<TratamentEntity>)

    /** Pentru backup: si randurile sterse logic. `sters = 1` e stare, nu absenta. */
    @Query("SELECT * FROM tratamente")
    suspend fun toateInclusivSterse(): List<TratamentEntity>

    /** Numai pentru restaurare, sub tranzactie. */
    @Query("DELETE FROM tratamente")
    suspend fun stergeTot()
}
