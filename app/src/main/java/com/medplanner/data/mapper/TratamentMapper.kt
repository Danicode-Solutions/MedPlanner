package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.TipProgram
import com.medplanner.data.db.entitate.TipTerminare
import com.medplanner.data.db.entitate.TratamentEntity
import com.medplanner.domain.model.Program
import com.medplanner.domain.model.Terminare
import com.medplanner.domain.model.Tratament

fun TratamentEntity.spreDomeniu(): Tratament = Tratament(
    id = id,
    gospodarieId = gospodarieId,
    persoanaId = persoanaId,
    denumire = denumire,
    doza = doza,
    forma = forma,
    pozaCale = pozaCale,
    note = note,
    relatieMasa = relatieMasa,
    dataStart = dataStart,
    terminare = terminareDeDomeniu(),
    program = programDeDomeniu(),
    stocCurent = stocCurent,
    unitatePeDoza = unitatePeDoza,
    pragZile = pragZile,
    activ = activ,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

private fun TratamentEntity.terminareDeDomeniu(): Terminare = when (tipTerminare) {
    TipTerminare.FARA_TERMEN -> Terminare.FaraTermen
    TipTerminare.LA_DATA -> Terminare.LaData(
        requireNotNull(dataStop) { "Tratamentul $id are tipTerminare LA_DATA dar coloana dataStop este goala." }
    )
    TipTerminare.DUPA_N_ZILE -> Terminare.DupaNZile(
        requireNotNull(numarZile) { "Tratamentul $id are tipTerminare DUPA_N_ZILE dar coloana numarZile este goala." }
    )
}

private fun TratamentEntity.programDeDomeniu(): Program = when (tipProgram) {
    TipProgram.PROGRAMAT -> Program.Programat(
        ore = requireNotNull(ore) { "Tratamentul $id are tipProgram PROGRAMAT dar coloana ore este goala." },
        tipar = requireNotNull(tiparZile) { "Tratamentul $id are tipProgram PROGRAMAT dar coloana tiparZile este goala." },
        zileSaptamana = zileSaptamana ?: emptySet(),
        intervalZile = intervalZile,
    )
    TipProgram.INTERVAL -> Program.Interval(
        oraAncora = requireNotNull(oraAncora) { "Tratamentul $id are tipProgram INTERVAL dar coloana oraAncora este goala." },
        intervalOre = requireNotNull(intervalOre) { "Tratamentul $id are tipProgram INTERVAL dar coloana intervalOre este goala." },
    )
    TipProgram.LA_NEVOIE -> Program.LaNevoie(
        intervalMinimMinute = intervalMinimMinute,
        maximZilnic = maximZilnic,
    )
}

fun Tratament.spreEntitate(): TratamentEntity {
    val programat = program as? Program.Programat
    val interval = program as? Program.Interval
    val laNevoie = program as? Program.LaNevoie

    return TratamentEntity(
        id = id,
        gospodarieId = gospodarieId,
        persoanaId = persoanaId,
        denumire = denumire,
        doza = doza,
        forma = forma,
        pozaCale = pozaCale,
        note = note,
        relatieMasa = relatieMasa,
        dataStart = dataStart,

        tipTerminare = when (terminare) {
            is Terminare.FaraTermen -> TipTerminare.FARA_TERMEN
            is Terminare.LaData -> TipTerminare.LA_DATA
            is Terminare.DupaNZile -> TipTerminare.DUPA_N_ZILE
        },
        dataStop = (terminare as? Terminare.LaData)?.data,
        numarZile = (terminare as? Terminare.DupaNZile)?.zile,

        tipProgram = when (program) {
            is Program.Programat -> TipProgram.PROGRAMAT
            is Program.Interval -> TipProgram.INTERVAL
            is Program.LaNevoie -> TipProgram.LA_NEVOIE
        },
        ore = programat?.ore,
        tiparZile = programat?.tipar,
        zileSaptamana = programat?.zileSaptamana,
        intervalZile = programat?.intervalZile,
        oraAncora = interval?.oraAncora,
        intervalOre = interval?.intervalOre,
        intervalMinimMinute = laNevoie?.intervalMinimMinute,
        maximZilnic = laNevoie?.maximZilnic,

        stocCurent = stocCurent,
        unitatePeDoza = unitatePeDoza,
        pragZile = pragZile,
        activ = activ,
        creatLa = creatLa,
        modificatLa = modificatLa,
        dispozitivOrigine = dispozitivOrigine,
        sters = sters,
        sincronizatLa = sincronizatLa,
    )
}
