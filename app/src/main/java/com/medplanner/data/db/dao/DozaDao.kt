package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.DozaEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DozaDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insereaza(doze: List<DozaEntity>)

    @Update
    suspend fun actualizeaza(doza: DozaEntity)

    @Query("SELECT * FROM doze WHERE id = :id AND sters = 0")
    suspend fun dupaId(id: String): DozaEntity?

    /**
     * Prima doza scadenta din intreaga baza, indiferent de persoana.
     * Faza 1B armeaza o singura alarma, pentru randul returnat de aceasta interogare.
     */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) > :acum
        ORDER BY COALESCE(amanatPanaLa, programatLa) ASC
        LIMIT 1
        """
    )
    suspend fun urmatoareaScadenta(acum: Long): DozaEntity?

    /** Doze cu ora efectiva trecuta care nu au sunat niciodata. Sursa de adevar a cainelui de paza. */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) <= :acum
          AND declansatLa IS NULL
        ORDER BY COALESCE(amanatPanaLa, programatLa) ASC
        """
    )
    suspend fun ratateNedeclansate(acum: Long): List<DozaEntity>

    @Query("SELECT * FROM doze WHERE sters = 0 AND tratamentId = :tratamentId ORDER BY programatLa")
    suspend fun aleTratamentului(tratamentId: String): List<DozaEntity>

    /** Dozele in asteptare a caror ora efectiva cade intr-o fereastra data. */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) BETWEEN :de AND :panaLa
        ORDER BY persoanaId, programatLa
        """
    )
    suspend fun scadenteIntre(de: Long, panaLa: Long): List<DozaEntity>

    @Query("SELECT * FROM doze WHERE sters = 0 AND programatLa BETWEEN :de AND :panaLa ORDER BY programatLa")
    fun intreMomente(de: Long, panaLa: Long): Flow<List<DozaEntity>>

    /** Restantele: ora trecuta, inca neconfirmate, oricat de vechi. */
    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0
          AND stare = 'IN_ASTEPTARE'
          AND COALESCE(amanatPanaLa, programatLa) <= :acum
        ORDER BY programatLa DESC
        """
    )
    fun restante(acum: Long): Flow<List<DozaEntity>>

    @Query("UPDATE doze SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id IN (:ids)")
    suspend fun stergeLogic(ids: List<String>, acum: Long)

    /** Numai pentru teste: numara inclusiv randurile sterse logic. */
    @Query("SELECT COUNT(*) FROM doze")
    suspend fun numarTotalInclusivSterse(): Int
}
