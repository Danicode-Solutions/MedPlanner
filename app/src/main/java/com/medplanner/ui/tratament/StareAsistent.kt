package com.medplanner.ui.tratament

import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.RelatieMasa
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.TiparZile
import com.medplanner.domain.model.Tratament
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class PasAsistent { PERSOANA, PROGRAM, PERIOADA, STOC, REZUMAT }

enum class AlegereProgram { ORE_FIXE, INTERVAL, LA_NEVOIE }

enum class AlegereTerminare { FARA_TERMEN, LA_DATA, DUPA_N_ZILE }

/**
 * Starea celor cinci pasi, in forma bruta.
 *
 * Campurile sunt plate si toleranta la valori incomplete, pentru ca asistentul
 * trebuie sa poata exista si intr-o stare invalida — utilizatorul e la mijlocul
 * completarii. Conversia spre [Tratament] se face doar cand validarea trece.
 */
data class StareAsistent(
    val pasCurent: PasAsistent = PasAsistent.PERSOANA,
    val idExistent: String? = null,

    // Pasul 1
    val persoanaId: String? = null,
    val denumire: String = "",
    val doza: String = "",
    val forma: FormaMedicament = FormaMedicament.PASTILA,
    val pozaCale: String? = null,

    // Pasul 2
    val alegereProgram: AlegereProgram = AlegereProgram.ORE_FIXE,
    val ore: List<LocalTime> = listOf(LocalTime.of(8, 0)),
    val tiparZile: TiparZile = TiparZile.ZILNIC,
    val zileSaptamana: Set<DayOfWeek> = emptySet(),
    val intervalZile: Int = 2,
    val oraAncora: LocalTime = LocalTime.of(6, 0),
    val intervalOre: Int = 8,
    val intervalMinimMinute: Int? = null,
    val maximZilnic: Int? = null,

    // Pasul 3
    val dataStart: LocalDate = LocalDate.now(),
    val alegereTerminare: AlegereTerminare = AlegereTerminare.FARA_TERMEN,
    val dataStop: LocalDate? = null,
    val numarZile: Int? = null,
    val relatieMasa: RelatieMasa = RelatieMasa.INDIFERENT,

    // Pasul 4
    val stocCurent: Double? = null,
    val unitatePeDoza: Double = 1.0,
    val pragZile: Int? = null,

    /**
     * Campurile optionale al caror text tastat nu e un numar valid (cheie -> text).
     * Fara ele, un text gresit ar arata ca „necompletat" si tratamentul s-ar
     * salva fara stoc sau fara limite, desi campul e rosu.
     */
    val campuriInvalide: Map<String, String> = emptyMap(),
)

/**
 * Eticheta butonului principal de jos. Pasul de stoc se poate sari, dar numai
 * cat campul „Câte unități ai" e gol: dupa ce ai scris ceva (chiar si un text
 * gresit, pe care campul il arata in rosu), „Sar peste" ar minti.
 */
fun etichetaButonInainte(stare: StareAsistent): String {
    if (stare.pasCurent != PasAsistent.STOC) return "Continuă"
    // Orice camp al pasului completat (sau cu text gresit) il face nesarit:
    // validarea de la rezumat se uita la toate trei.
    val completat = stare.stocCurent != null || stare.pragZile != null ||
        "stocCurent" in stare.campuriInvalide || "pragZile" in stare.campuriInvalide
    return if (completat) "Continuă" else "Sar peste"
}

/**
 * S-a schimbat ceva fata de starea cu care s-a deschis asistentul?
 *
 * Pasul curent nu conta: sa umbli intre pasi fara sa completezi nimic nu pune
 * in pericol nicio munca, deci iesirea nu are de ce sa intrebe.
 */
fun areModificari(stare: StareAsistent, initiala: StareAsistent): Boolean =
    stare.copy(pasCurent = initiala.pasCurent) != initiala

/** Pune sau scoate textul invalid al unui camp optional. */
fun StareAsistent.cuTextInvalid(cheie: String, text: String?): StareAsistent =
    copy(campuriInvalide = if (text == null) campuriInvalide - cheie else campuriInvalide + (cheie to text))

/**
 * Tratamentul, sau `null` cat timp validarea are probleme.
 *
 * Un tratament invalid nu are voie sa existe nici macar tranzitoriu: tipurile
 * sigilate din domeniu valideaza in `init` si ar arunca.
 */
fun StareAsistent.spreTratament(
    gospodarieId: String,
    dispozitivOrigine: String,
    acum: Long,
    id: String,
): Tratament? {
    if (valideaza(this).isNotEmpty()) return null

    return Tratament(
        id = idExistent ?: id,
        gospodarieId = gospodarieId,
        persoanaId = persoanaId!!,
        denumire = denumire.trim(),
        doza = doza.trim(),
        forma = forma,
        pozaCale = pozaCale,
        relatieMasa = relatieMasa,
        dataStart = dataStart,
        terminare = when (alegereTerminare) {
            AlegereTerminare.FARA_TERMEN -> Terminare.FaraTermen
            AlegereTerminare.LA_DATA -> Terminare.LaData(dataStop!!)
            AlegereTerminare.DUPA_N_ZILE -> Terminare.DupaNZile(numarZile!!)
        },
        program = when (alegereProgram) {
            AlegereProgram.ORE_FIXE -> Program.Programat(
                ore = ore.sorted(),
                tipar = tiparZile,
                zileSaptamana = zileSaptamana,
                intervalZile = intervalZile.takeIf { tiparZile == TiparZile.LA_N_ZILE },
            )
            AlegereProgram.INTERVAL -> Program.Interval(oraAncora, intervalOre)
            AlegereProgram.LA_NEVOIE -> Program.LaNevoie(intervalMinimMinute, maximZilnic)
        },
        stocCurent = stocCurent,
        // Fara stoc urmarit, consumul pe doza nu conteaza; un camp golit (0) nu
        // ajunge ca 0 in baza.
        unitatePeDoza = unitatePeDoza.takeIf { it > 0.0 } ?: 1.0,
        pragZile = pragZile,
        creatLa = acum,
        modificatLa = acum,
        dispozitivOrigine = dispozitivOrigine,
    )
}
