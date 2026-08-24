package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.domain.Ceas
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Randul propriu al acestui telefon in gospodarie.
 *
 * `ultimaSincronizare` se replica, si e singura informatie pe care celelalte
 * telefoane o au despre cat de proaspete sunt datele mele. De asta fiecare
 * scriere lasa `sincronizatLa = null`: fara plecarea ei, un ingrijitor ar crede
 * pentru totdeauna ca n-am mai dat semne de viata de la prima sincronizare.
 */
@Singleton
class DispozitivRepository @Inject constructor(
    private val dao: DispozitivDao,
    private val ceas: Ceas,
    private val identitate: IdentitateDispozitiv,
) {

    fun toate(): Flow<List<DispozitivEntity>> = dao.toate()

    suspend fun alMeu(): DispozitivEntity? = dao.dupaId(identitate.dispozitivId)

    /**
     * Idempotent, si NU suprascrie ce a ales utilizatorul.
     *
     * Se cheama la fiecare pornire, iar un utilizator care si-a numit telefonul
     * „Telefonul lui tata" nu vrea sa-l gaseasca redenumit „Acest telefon" dupa
     * o repornire.
     */
    suspend fun asiguraRandulMeu(nume: String = "Acest telefon") {
        if (alMeu() != null) return

        val acum = ceas.acum().toEpochMilli()
        dao.insereaza(
            DispozitivEntity(
                id = identitate.dispozitivId,
                gospodarieId = identitate.gospodarieId,
                nume = nume,
                tokenFCM = null,
                esteIngrijitor = false,
                ultimaSincronizare = null,
                ultimulSemnDeViata = acum,
                creatLa = acum,
                modificatLa = acum,
                dispozitivOrigine = identitate.dispozitivId,
                sters = false,
                sincronizatLa = null,
            )
        )
    }

    suspend fun insemneazaSincronizare() {
        val acum = ceas.acum().toEpochMilli()
        scrie { it.copy(ultimaSincronizare = acum, ultimulSemnDeViata = acum) }
    }

    suspend fun seteazaIngrijitor(este: Boolean) = scrie { it.copy(esteIngrijitor = este) }

    suspend fun redenumeste(nume: String) = scrie { it.copy(nume = nume) }

    private suspend fun scrie(transformare: (DispozitivEntity) -> DispozitivEntity) {
        asiguraRandulMeu()
        val curent = alMeu() ?: return
        dao.insereaza(
            transformare(curent).copy(
                modificatLa = ceas.acum().toEpochMilli(),
                dispozitivOrigine = identitate.dispozitivId,
                sincronizatLa = null,
            )
        )
    }
}
