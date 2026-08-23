package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.medplanner.data.db.entitate.EvenimentAlarmaEntity

@Dao
interface EvenimentAlarmaDao {

    @Insert
    suspend fun insereaza(eveniment: EvenimentAlarmaEntity)

    @Query("SELECT * FROM evenimente_alarma WHERE actualAt >= :de ORDER BY actualAt DESC")
    suspend fun de(de: Long): List<EvenimentAlarmaEntity>

    /** Jurnalul se pastreaza 30 de zile. Aici e singura stergere fizica din tot proiectul. */
    @Query("DELETE FROM evenimente_alarma WHERE actualAt < :inainteDe")
    suspend fun curata(inainteDe: Long)
}
