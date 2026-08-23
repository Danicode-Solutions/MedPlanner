package com.medplanner.data.db.entitate

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Cursorul de extragere, strict local — nu se replica niciodata.
 *
 * Sta in Room, nu in SharedPreferences, ca sa poata fi scris in ACEEASI
 * tranzactie cu modificarile pe care le confirma. Un cursor din afara
 * tranzactiei poate avansa peste o aplicare esuata, iar modificarile sarite
 * astfel nu se mai cer niciodata — pierdere tacuta si permanenta.
 */
@Entity(tableName = "stare_sincronizare")
data class StareSincronizareEntity(
    @PrimaryKey val id: String,
    val cursor: Long,
    val ultimaRunda: Long?,
) {
    companion object {
        const val RAND_UNIC = "unic"
    }
}
