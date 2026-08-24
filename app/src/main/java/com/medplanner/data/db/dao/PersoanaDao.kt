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

    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM persoane WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): PersoanaEntity?

    /**
     * Outbox-ul: ce s-a schimbat local de la ultima confirmare.
     *
     * Randurile sterse logic intra si ele — o stergere care nu se replica
     * inseamna un rand care reapare, trimis inapoi de celalalt telefon.
     */
    @Query("SELECT * FROM persoane WHERE sincronizatLa IS NULL OR sincronizatLa < modificatLa")
    suspend fun deTrimis(): List<PersoanaEntity>

    /**
     * „Randul asta, in versiunea asta, a plecat."
     *
     * Conditia pe `modificatLa` face marcarea sigura fara sa depinda de ceas:
     * daca utilizatorul a editat intre adunarea lotului si confirmarea lui,
     * versiunea nu se mai potriveste, nimic nu se marcheaza, si randul pleaca
     * la runda urmatoare.
     */
    @Query(
        "UPDATE persoane SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
}
