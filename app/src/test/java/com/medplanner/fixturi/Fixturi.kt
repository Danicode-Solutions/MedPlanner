package com.medplanner.fixturi

import com.medplanner.data.IdentitateDispozitiv
import com.medplanner.data.db.MedPlannerDatabase
import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.repository.DozaRepository
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TipProgram
import com.medplanner.data.db.entitate.TipTerminare
import com.medplanner.data.db.entitate.TratamentEntity
import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.MotivStoc
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.StareDoza
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

const val GOSPODARIE = "gosp-test"
const val DISPOZITIV = "disp-test"
val ZONA_RO: ZoneId = ZoneId.of("Europe/Bucharest")

/** Ceas controlabil din teste. Faza 1B depinde de el ca sa nu astepte ore reale. */
class CeasFix(
    private var moment: Instant,
    private var zona: ZoneId = ZONA_RO,
) : Ceas {
    override fun acum(): Instant = moment
    override fun zona(): ZoneId = zona

    fun avanseaza(secunde: Long) {
        moment = moment.plusSeconds(secunde)
    }

    fun schimbaZona(noua: ZoneId) {
        zona = noua
    }
}

fun tratamentProgramat(
    id: String = "tr-1",
    ore: List<LocalTime>,
    tipar: TiparZile = TiparZile.ZILNIC,
    zileSaptamana: Set<DayOfWeek> = emptySet(),
    intervalZile: Int? = null,
    dataStart: LocalDate,
    terminare: Terminare = Terminare.FaraTermen,
    unitatePeDoza: Double = 1.0,
    stocCurent: Double? = null,
    pragZile: Int? = null,
): Tratament = Tratament(
    id = id,
    gospodarieId = GOSPODARIE,
    persoanaId = "pers-1",
    denumire = "Test",
    doza = "1 pastila",
    forma = FormaMedicament.PASTILA,
    dataStart = dataStart,
    terminare = terminare,
    program = Program.Programat(ore, tipar, zileSaptamana, intervalZile),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)

fun tratamentInterval(
    id: String = "tr-1",
    oraAncora: LocalTime,
    intervalOre: Int,
    dataStart: LocalDate,
    terminare: Terminare = Terminare.FaraTermen,
    unitatePeDoza: Double = 1.0,
    stocCurent: Double? = null,
    pragZile: Int? = null,
): Tratament = Tratament(
    id = id,
    gospodarieId = GOSPODARIE,
    persoanaId = "pers-1",
    denumire = "Test",
    doza = "1 pastila",
    forma = FormaMedicament.PASTILA,
    dataStart = dataStart,
    terminare = terminare,
    program = Program.Interval(oraAncora, intervalOre),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)

fun persoana(
    id: String = "pers-1",
    nume: String,
    culoare: Int = 0xFF4CAF50.toInt(),
): Persoana = Persoana(
    id = id,
    gospodarieId = GOSPODARIE,
    nume = nume,
    culoare = culoare,
    initiala = nume.first().uppercase(),
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)

/**
 * Entitati direct, nu modele de domeniu.
 *
 * Sincronizarea lucreaza pe entitati, si are nevoie de control exact peste
 * `modificatLa` si `sincronizatLa` — campuri pe care repository-urile le
 * stampileaza singure, tocmai ca sa nu poata fi gresite in restul aplicatiei.
 */
fun persoanaEntity(
    id: String,
    nume: String = "Maria",
    modificatLa: Long,
    sincronizatLa: Long?,
    sters: Boolean = false,
    gospodarieId: String = GOSPODARIE,
    dispozitivOrigine: String = DISPOZITIV,
): PersoanaEntity = PersoanaEntity(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = null,
    culoare = -16777216,
    initiala = nume.take(1).uppercase(),
    note = "",
    medicNume = null,
    medicTelefon = null,
    activa = true,
    dispozitivProprietarId = null,
    escaladareMinute = null,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

/** Entitate directa, ca `persoanaEntity` — necesara acolo unde testul are nevoie de campuri (`sters`, `pozaCale`) pe care modelul de domeniu nu le expune direct la constructie. */
fun tratamentEntity(
    id: String,
    pozaCale: String? = null,
    sters: Boolean = false,
    persoanaId: String = "pers-1",
    denumire: String = "Test",
    modificatLa: Long = 1L,
    sincronizatLa: Long? = null,
    gospodarieId: String = GOSPODARIE,
    dispozitivOrigine: String = DISPOZITIV,
): TratamentEntity = TratamentEntity(
    id = id,
    gospodarieId = gospodarieId,
    persoanaId = persoanaId,
    denumire = denumire,
    doza = "1 pastila",
    forma = FormaMedicament.PASTILA,
    pozaCale = pozaCale,
    note = null,
    relatieMasa = RelatieMasa.INDIFERENT,
    dataStart = LocalDate.of(2026, 1, 1),
    tipTerminare = TipTerminare.FARA_TERMEN,
    dataStop = null,
    numarZile = null,
    tipProgram = TipProgram.PROGRAMAT,
    ore = listOf(LocalTime.of(8, 0)),
    tiparZile = TiparZile.ZILNIC,
    zileSaptamana = emptySet(),
    intervalZile = null,
    oraAncora = null,
    intervalOre = null,
    intervalMinimMinute = null,
    maximZilnic = null,
    stocCurent = null,
    unitatePeDoza = 1.0,
    pragZile = null,
    activ = true,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

fun dozaEntity(
    id: String,
    programatLa: Long,
    stare: StareDoza = StareDoza.IN_ASTEPTARE,
    confirmatLa: Long? = null,
    modificatLa: Long = 1L,
    sincronizatLa: Long? = null,
    tratamentId: String = "tr-1",
    persoanaId: String = "pers-1",
    dispozitivOrigine: String = DISPOZITIV,
): DozaEntity = DozaEntity(
    id = id,
    gospodarieId = GOSPODARIE,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = programatLa,
    programatLocal = LocalDateTime.ofInstant(Instant.ofEpochMilli(programatLa), ZONA_RO),
    stare = stare,
    amanatPanaLa = null,
    numarAmanari = 0,
    declansatLa = null,
    confirmatLa = confirmatLa,
    nota = null,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = false,
    sincronizatLa = sincronizatLa,
)

fun identitateFixa(
    dispozitivId: String = DISPOZITIV,
    gospodarieId: String = GOSPODARIE,
): IdentitateDispozitiv = object : IdentitateDispozitiv {
    override val dispozitivId = dispozitivId
    override val gospodarieId = gospodarieId
}

/**
 * Constructorul de repository pentru teste.
 *
 * Exista ca o schimbare de semnatura sa atinga un singur loc, nu douazeci de
 * fisiere de test — cum s-a intamplat cand rutarea a adaugat doi parametri.
 */
fun dozaRepository(
    db: MedPlannerDatabase,
    ceas: Ceas,
    dispozitivId: String = DISPOZITIV,
): DozaRepository = DozaRepository(
    db.dozaDao(),
    ceas,
    db.dispozitivDao(),
    identitateFixa(dispozitivId),
)

fun dispozitiv(
    id: String,
    nume: String = id,
    esteIngrijitor: Boolean = false,
    ultimaSincronizare: Long? = null,
    modificatLa: Long = 1L,
    sincronizatLa: Long? = null,
): DispozitivEntity = DispozitivEntity(
    id = id,
    gospodarieId = GOSPODARIE,
    nume = nume,
    tokenFCM = null,
    esteIngrijitor = esteIngrijitor,
    ultimaSincronizare = ultimaSincronizare,
    ultimulSemnDeViata = ultimaSincronizare,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = id,
    sters = false,
    sincronizatLa = sincronizatLa,
)

fun miscareEntity(
    id: String,
    modificatLa: Long,
    sincronizatLa: Long? = null,
    tratamentId: String = "tr-1",
    delta: Double = -1.0,
): MiscareStocEntity = MiscareStocEntity(
    id = id,
    gospodarieId = GOSPODARIE,
    tratamentId = tratamentId,
    delta = delta,
    motiv = MotivStoc.DOZA,
    dozaId = null,
    laData = modificatLa,
    creatLa = 1L,
    modificatLa = modificatLa,
    dispozitivOrigine = DISPOZITIV,
    sters = false,
    sincronizatLa = sincronizatLa,
)

fun doza(
    id: String,
    programatLa: Instant,
    stare: StareDoza = StareDoza.IN_ASTEPTARE,
    confirmatLa: Instant? = null,
    tratamentId: String = "tr-1",
): Doza = Doza(
    id = id,
    gospodarieId = GOSPODARIE,
    tratamentId = tratamentId,
    persoanaId = "pers-1",
    programatLa = programatLa,
    programatLocal = LocalDateTime.ofInstant(programatLa, ZONA_RO),
    stare = stare,
    confirmatLa = confirmatLa,
    creatLa = 0L,
    modificatLa = 0L,
    dispozitivOrigine = DISPOZITIV,
)
