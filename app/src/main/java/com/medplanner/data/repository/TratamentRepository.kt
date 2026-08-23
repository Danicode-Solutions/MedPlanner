package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.TratamentDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Tratament
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class TratamentRepository @Inject constructor(
    private val dao: TratamentDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    /**
     * Orice scriere locala stampileaza momentul modificarii, dispozitivul de origine,
     * si reintra in coada de sincronizare punand `sincronizatLa` pe null.
     */
    suspend fun salveaza(tratament: Tratament) {
        val acum = ceas.acum().toEpochMilli()
        val pregatit = tratament.copy(
            gospodarieId = identitate.gospodarieId,
            modificatLa = acum,
            creatLa = if (tratament.creatLa == 0L) acum else tratament.creatLa,
            dispozitivOrigine = identitate.dispozitivId,
            sincronizatLa = null,
        )
        dao.insereaza(pregatit.spreEntitate())
    }

    suspend fun dupaId(id: String): Tratament? = dao.dupaId(id)?.spreDomeniu()

    suspend fun toateActive(): List<Tratament> = dao.toateActive().map { it.spreDomeniu() }

    fun activeFlow(): Flow<List<Tratament>> =
        dao.activeFlow().map { lista -> lista.map { it.spreDomeniu() } }

    suspend fun alePersoaneiAcum(persoanaId: String): List<Tratament> =
        dao.alePersoaneiAcum(persoanaId).map { it.spreDomeniu() }

    fun alePersoanei(persoanaId: String): Flow<List<Tratament>> =
        dao.alePersoanei(persoanaId).map { lista -> lista.map { it.spreDomeniu() } }

    suspend fun sterge(id: String) = dao.stergeLogic(id, ceas.acum().toEpochMilli())
}
