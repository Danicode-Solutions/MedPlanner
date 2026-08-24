package com.medplanner.data.repository

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.dao.DispozitivDao
import com.medplanner.data.db.dao.DozaDao
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.db.proiectie.DozaDeVegheat
import com.medplanner.data.mapper.spreDomeniu
import com.medplanner.data.mapper.spreEntitate
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.StareDoza
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant
import javax.inject.Inject

class DozaRepository @Inject constructor(
    private val dao: DozaDao,
    private val ceas: Ceas,
    private val dispozitive: DispozitivDao,
    private val identitate: IdentitateDispozitiv,
) {

    suspend fun dupaId(id: String): Doza? = dao.dupaId(id)?.spreDomeniu()

    suspend fun aleTratamentului(tratamentId: String): List<Doza> =
        dao.aleTratamentului(tratamentId).map { it.spreDomeniu() }

    suspend fun creeaza(doza: Doza) = dao.insereaza(listOf(doza.spreEntitate()))

    /**
     * Semnatura publica nu se schimba: motorul de alarme si cainele de paza
     * cheama exact ce chemau, iar rutarea se intampla dedesubt. Asa nu exista un
     * apelant care sa poata uita s-o aplice.
     */
    suspend fun urmatoareaScadenta(): Doza? = dao.urmatoareaScadentaRutata(
        acum = ceas.acum().toEpochMilli(),
        eu = identitate.dispozitivId,
        pentruToti = armezPentruToti(),
    )?.spreDomeniu()

    suspend fun ratateNedeclansate(): List<Doza> = dao.ratateNedeclansateRutate(
        acum = ceas.acum().toEpochMilli(),
        eu = identitate.dispozitivId,
        pentruToti = armezPentruToti(),
    ).map { it.spreDomeniu() }

    /**
     * O gospodarie cu cel mult un dispozitiv inregistrat armeaza pentru toata
     * lumea — inclusiv inainte de prima inrolare, cand tabela e goala.
     */
    private suspend fun armezPentruToti(): Boolean = dispozitive.numar() <= 1

    /**
     * Ultimele doua zile de doze in asteptare cu escaladare. Doua zile, nu
     * treizeci: o restanta veche e o problema de aderenta, nu o urgenta despre
     * care sa suni pe cineva la trei noaptea.
     */
    suspend fun deVegheat(): List<DozaDeVegheat> =
        dao.deVegheat(ceas.acum().minus(Duration.ofDays(2)).toEpochMilli())

    /**
     * Proiectiile pentru ecranul Azi se expun ca atare, fara mapare spre domeniu:
     * sunt forme de afisare, nu concepte de domeniu, iar un al doilea tip
     * identic ar fi duplicare fara castig.
     */
    fun cuContextIntre(de: Instant, panaLa: Instant): Flow<List<DozaCuContext>> =
        dao.cuContextIntre(de.toEpochMilli(), panaLa.toEpochMilli())

    fun restanteCuContext(acum: Instant): Flow<List<DozaCuContext>> =
        dao.restanteCuContext(acum.toEpochMilli())

    fun istoric(persoanaId: String?, de: Instant, panaLa: Instant): Flow<List<DozaCuContext>> =
        dao.istoric(persoanaId, de.toEpochMilli(), panaLa.toEpochMilli())

    fun alePersoaneiIntre(persoanaId: String, de: Instant, panaLa: Instant): Flow<List<Doza>> =
        dao.alePersoaneiIntre(persoanaId, de.toEpochMilli(), panaLa.toEpochMilli())
            .map { lista -> lista.map { it.spreDomeniu() } }

    fun ultimeleLuari(): Flow<Map<String, Instant>> =
        dao.ultimeleLuari().map { lista ->
            lista.associate { it.tratamentId to Instant.ofEpochMilli(it.ultima) }
        }

    fun restante(): Flow<List<Doza>> =
        dao.restante(ceas.acum().toEpochMilli()).map { lista -> lista.map { it.spreDomeniu() } }

    /**
     * Toate dozele in asteptare a caror ora efectiva cade in aceeasi fereastra
     * cu doza data. Doua medicamente la 08:00 produc UN ecran de alarma, nu doua
     * alarme suprapuse care se calca in sunet.
     */
    suspend fun simultaneCu(dozaId: String, toleranta: Duration): List<Doza> {
        val referinta = dao.dupaId(dozaId)?.spreDomeniu() ?: return emptyList()
        val centru = referinta.oraEfectiva.toEpochMilli()
        return dao.scadenteIntre(centru - toleranta.toMillis(), centru + toleranta.toMillis())
            .map { it.spreDomeniu() }
    }

    fun intreMomente(de: Instant, panaLa: Instant): Flow<List<Doza>> =
        dao.intreMomente(de.toEpochMilli(), panaLa.toEpochMilli())
            .map { lista -> lista.map { it.spreDomeniu() } }

    /** Confirmarea accepta un moment explicit, pentru bifarea retroactiva onesta. */
    suspend fun confirma(dozaId: String, laMomentul: Instant = ceas.acum()) {
        actualizeaza(dozaId) {
            it.copy(stare = StareDoza.LUATA, confirmatLa = laMomentul, amanatPanaLa = null)
        }
    }

    suspend fun sari(dozaId: String) {
        actualizeaza(dozaId) { it.copy(stare = StareDoza.SARITA, amanatPanaLa = null) }
    }

    suspend fun amana(dozaId: String, panaLa: Instant) {
        actualizeaza(dozaId) { it.copy(amanatPanaLa = panaLa, numarAmanari = it.numarAmanari + 1) }
    }

    suspend fun marcheazaDeclansata(dozaId: String, laMomentul: Instant = ceas.acum()) {
        actualizeaza(dozaId) { it.copy(declansatLa = laMomentul) }
    }

    private suspend fun actualizeaza(dozaId: String, transformare: (Doza) -> Doza) {
        val curenta = dao.dupaId(dozaId)?.spreDomeniu() ?: return
        val noua = transformare(curenta).copy(
            modificatLa = ceas.acum().toEpochMilli(),
            sincronizatLa = null,
        )
        dao.actualizeaza(noua.spreEntitate())
    }
}
