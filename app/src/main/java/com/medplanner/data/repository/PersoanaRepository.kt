package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.PersoanaDao
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Persoana
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PersoanaRepository @Inject constructor(
    private val dao: PersoanaDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    suspend fun salveaza(persoana: Persoana) {
        val acum = ceas.acum().toEpochMilli()
        val pregatita = persoana.copy(
            gospodarieId = identitate.gospodarieId,
            modificatLa = acum,
            creatLa = if (persoana.creatLa == 0L) acum else persoana.creatLa,
            dispozitivOrigine = identitate.dispozitivId,
            sincronizatLa = null,
        )
        dao.insereaza(pregatita.spreEntitate())
    }

    suspend fun dupaId(id: String): Persoana? = dao.dupaId(id)?.spreDomeniu()

    fun dupaIdFlow(id: String): Flow<Persoana?> =
        dao.dupaIdFlow(id).map { it?.spreDomeniu() }

    fun active(): Flow<List<Persoana>> =
        dao.active().map { lista -> lista.map { it.spreDomeniu() } }

    fun toate(): Flow<List<Persoana>> =
        dao.toate().map { lista -> lista.map { it.spreDomeniu() } }

    suspend fun sterge(id: String) = dao.stergeLogic(id, ceas.acum().toEpochMilli())
}
