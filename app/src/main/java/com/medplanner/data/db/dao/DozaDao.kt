package com.medplanner.data.db.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.data.db.proiectie.DozaDeVegheat
import com.medplanner.data.db.proiectie.UltimaLuare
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

    /**
     * Prima doza scadenta DINTRE CELE CARE MA PRIVESC.
     *
     * `:pentruToti` vine din regula pura `armezPentru`: e adevarat cand
     * gospodaria are cel mult un dispozitiv. Conditia pe
     * `dispozitivProprietarId IS NULL` e cealalta jumatate a aceleiasi reguli —
     * o persoana pe care nimeni nu si-a asumat-o suna pe toate telefoanele.
     *
     * LEFT JOIN, nu JOIN. O doza a carei persoana lipseste din baza — replicarea
     * poate aduce dozele inaintea persoanei — trebuie sa sune, nu sa taca: cu
     * `p.dispozitivProprietarId IS NULL` adevarat pe randul absent, ea intra in
     * aceeasi ramura de siguranta ca o persoana fara proprietar.
     *
     * `p.id IS NULL OR p.sters = 0` e cealalta jumatate: o persoana care exista
     * si a fost stearsa logic NU trebuie sa mai sune. Absenta si stergerea sunt
     * lucruri diferite si se trateaza diferit.
     */
    @Query(
        """
        SELECT d.* FROM doze d
        LEFT JOIN persoane p ON p.id = d.persoanaId
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND COALESCE(d.amanatPanaLa, d.programatLa) > :acum
          AND (p.id IS NULL OR p.sters = 0)
          AND (:pentruToti OR p.dispozitivProprietarId IS NULL OR p.dispozitivProprietarId = :eu)
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) ASC
        LIMIT 1
        """
    )
    suspend fun urmatoareaScadentaRutata(acum: Long, eu: String, pentruToti: Boolean): DozaEntity?

    /**
     * Aceeasi rutare pentru cainele de paza.
     *
     * Filtrul trebuie sa fie aici, nu in MotorAlarme: paza citeste direct, iar
     * un filtru pus doar la armare ar face-o sa sune dozele altcuiva la 30 de
     * minute dupa, pe telefonul gresit.
     */
    @Query(
        """
        SELECT d.* FROM doze d
        LEFT JOIN persoane p ON p.id = d.persoanaId
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND COALESCE(d.amanatPanaLa, d.programatLa) <= :acum
          AND d.declansatLa IS NULL
          AND (p.id IS NULL OR p.sters = 0)
          AND (:pentruToti OR p.dispozitivProprietarId IS NULL OR p.dispozitivProprietarId = :eu)
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) ASC
        """
    )
    suspend fun ratateNedeclansateRutate(
        acum: Long,
        eu: String,
        pentruToti: Boolean,
    ): List<DozaEntity>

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

    /**
     * Cronologia unei zile, cu numele persoanei si al medicamentului.
     *
     * JOIN-urile poarta `sters = 0` pe ambele tabele: fara asta, stergerea unei
     * persoane ar lasa dozele ei orfane vizibile pe ecran.
     */
    @Query(
        """
        SELECT d.*, t.denumire AS denumire, t.doza AS dozaText, t.relatieMasa AS relatieMasa,
               p.nume AS numePersoana, p.initiala AS initiala, p.culoare AS culoare
        FROM doze d
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND COALESCE(d.amanatPanaLa, d.programatLa) BETWEEN :de AND :panaLa
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa)
        """
    )
    fun cuContextIntre(de: Long, panaLa: Long): Flow<List<DozaCuContext>>

    @Query(
        """
        SELECT d.*, t.denumire AS denumire, t.doza AS dozaText, t.relatieMasa AS relatieMasa,
               p.nume AS numePersoana, p.initiala AS initiala, p.culoare AS culoare
        FROM doze d
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND COALESCE(d.amanatPanaLa, d.programatLa) <= :acum
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) DESC
        """
    )
    fun restanteCuContext(acum: Long): Flow<List<DozaCuContext>>

    /**
     * Istoricul: acelasi context ca ecranul Azi, dar pe un interval, optional
     * pentru o singura persoana, cel mai recent intai.
     *
     * `:persoanaId IS NULL OR ...` tine ambele cazuri intr-o singura interogare;
     * doua metode aproape identice ar diverge la prima modificare a JOIN-urilor.
     */
    @Query(
        """
        SELECT d.*, t.denumire AS denumire, t.doza AS dozaText, t.relatieMasa AS relatieMasa,
               p.nume AS numePersoana, p.initiala AS initiala, p.culoare AS culoare
        FROM doze d
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        WHERE d.sters = 0
          AND (:persoanaId IS NULL OR d.persoanaId = :persoanaId)
          AND COALESCE(d.amanatPanaLa, d.programatLa) BETWEEN :de AND :panaLa
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa) DESC
        """
    )
    fun istoric(persoanaId: String?, de: Long, panaLa: Long): Flow<List<DozaCuContext>>

    @Query(
        """
        SELECT * FROM doze
        WHERE sters = 0 AND persoanaId = :persoanaId
          AND programatLa BETWEEN :de AND :panaLa
        ORDER BY programatLa
        """
    )
    fun alePersoaneiIntre(persoanaId: String, de: Long, panaLa: Long): Flow<List<DozaEntity>>

    @Query(
        """
        SELECT tratamentId AS tratamentId, MAX(confirmatLa) AS ultima
        FROM doze
        WHERE sters = 0 AND stare = 'LUATA' AND confirmatLa IS NOT NULL
        GROUP BY tratamentId
        """
    )
    fun ultimeleLuari(): Flow<List<UltimaLuare>>

    @Query("UPDATE doze SET sters = 1, modificatLa = :acum, sincronizatLa = NULL WHERE id IN (:ids)")
    suspend fun stergeLogic(ids: List<String>, acum: Long)

    /**
     * Dozele in asteptare pentru care un ingrijitor ar putea avea nevoie sa fie
     * alertat.
     *
     * LEFT JOIN pe dispozitive, nu JOIN: o persoana fara dispozitiv propriu
     * trebuie sa apara oricum — e chiar cazul in care nu se stie nimic despre
     * ea si trebuie alertat.
     *
     * Fereastra inferioara taie dozele foarte vechi: o restanta de acum doua
     * luni n-are nevoie de o alerta de escaladare la fiecare repornire.
     */
    @Query(
        """
        SELECT d.*, p.nume AS numePersoana, t.denumire AS denumire,
               p.escaladareMinute AS escaladareMinute,
               p.dispozitivProprietarId AS dispozitivProprietarId,
               disp.ultimaSincronizare AS ultimaSincronizareProprietar
        FROM doze d
        JOIN persoane p ON p.id = d.persoanaId AND p.sters = 0
        JOIN tratamente t ON t.id = d.tratamentId AND t.sters = 0
        LEFT JOIN dispozitive disp ON disp.id = p.dispozitivProprietarId AND disp.sters = 0
        WHERE d.sters = 0
          AND d.stare = 'IN_ASTEPTARE'
          AND p.escaladareMinute IS NOT NULL
          AND COALESCE(d.amanatPanaLa, d.programatLa) >= :de
        ORDER BY COALESCE(d.amanatPanaLa, d.programatLa)
        """
    )
    suspend fun deVegheat(de: Long): List<DozaDeVegheat>

    /** Numai pentru teste: numara inclusiv randurile sterse logic. */
    @Query("SELECT COUNT(*) FROM doze")
    suspend fun numarTotalInclusivSterse(): Int

    /** Pentru backup: si randurile sterse logic. `sters = 1` e stare, nu absenta. */
    @Query("SELECT * FROM doze")
    suspend fun toateInclusivSterse(): List<DozaEntity>

    /** Numai pentru restaurare, sub tranzactie. */
    @Query("DELETE FROM doze")
    suspend fun stergeTot()

    /**
     * Si randurile sterse logic. Fuziunea trebuie sa le vada: altfel o stergere
     * locala arata ca absenta, iar randul remote e rescris la fiecare runda.
     */
    @Query("SELECT * FROM doze WHERE id = :id")
    suspend fun dupaIdInclusivSters(id: String): DozaEntity?

    /**
     * Outbox-ul dozelor, cu fereastra din spec, sectiunea 15.4.
     *
     * Ultimele 30 de zile, plus TOATE dozele in asteptare, oricat de vechi:
     * o doza neconfirmata de acum doua luni e inca o decizie de luat, nu
     * istorie, si trebuie sa apara in restante pe ambele telefoane.
     */
    @Query(
        """
        SELECT * FROM doze
        WHERE (sincronizatLa IS NULL OR sincronizatLa < modificatLa)
          AND (programatLa >= :de OR stare = 'IN_ASTEPTARE')
        """
    )
    suspend fun deTrimisInFereastra(de: Long): List<DozaEntity>

    /** Vezi `PersoanaDao.marcheazaSincronizat` pentru de ce conditia pe versiune. */
    @Query(
        "UPDATE doze SET sincronizatLa = modificatLa " +
            "WHERE id = :id AND modificatLa = :modificatLaTrimis"
    )
    suspend fun marcheazaSincronizat(id: String, modificatLaTrimis: Long)
}
