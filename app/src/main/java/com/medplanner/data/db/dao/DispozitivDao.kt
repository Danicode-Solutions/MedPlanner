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

    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM dispozitive WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): DispozitivEntity?

    @Query("SELECT * FROM dispozitive WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<DispozitivEntity>

    /** Vezi `PersoanaDao.marcheazaSincronizat` pentru de ce conditia pe versiune. */
    @Query(
        "UPDATE dispozitive SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
}
