package com.medplanner.fixturi

import com.medplanner.domain.Ceas
import com.medplanner.domain.model.Doza
import com.medplanner.domain.model.FormaMedicament
import com.medplanner.domain.model.Persoana
import com.medplanner.domain.model.Program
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
