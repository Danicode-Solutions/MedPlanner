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

    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM gospodarii WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): GospodarieEntity?

    @Query("SELECT * FROM gospodarii WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<GospodarieEntity>

    /** Vezi `PersoanaDao.marcheazaSincronizat` pentru de ce conditia pe versiune. */
    @Query(
        "UPDATE gospodarii SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
}
