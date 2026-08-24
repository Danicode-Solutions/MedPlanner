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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereazaToate(miscari: List<MiscareStocEntity>)

    /** Pentru backup: si randurile sterse logic. `sters = 1` e stare, nu absenta. */
    @Query("SELECT * FROM miscari_stoc")
    suspend fun toateInclusivSterse(): List<MiscareStocEntity>

    /** Numai pentru restaurare, sub tranzactie. */
    @Query("DELETE FROM miscari_stoc")
    suspend fun stergeTot()

    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM miscari_stoc WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): MiscareStocEntity?

    @Query("SELECT * FROM miscari_stoc WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<MiscareStocEntity>

    /** Vezi `PersoanaDao.marcheazaSincronizat` pentru de ce conditia pe versiune. */
    @Query(
        "UPDATE miscari_stoc SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
}
