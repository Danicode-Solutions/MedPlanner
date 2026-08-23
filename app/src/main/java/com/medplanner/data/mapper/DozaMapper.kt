package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.domain.model.Doza
import java.time.Instant

fun DozaEntity.spreDomeniu(): Doza = Doza(
    id = id,
    gospodarieId = gospodarieId,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = Instant.ofEpochMilli(programatLa),
    programatLocal = programatLocal,
    stare = stare,
    amanatPanaLa = amanatPanaLa?.let(Instant::ofEpochMilli),
    numarAmanari = numarAmanari,
    declansatLa = declansatLa?.let(Instant::ofEpochMilli),
    confirmatLa = confirmatLa?.let(Instant::ofEpochMilli),
    nota = nota,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

fun Doza.spreEntitate(): DozaEntity = DozaEntity(
    id = id,
    gospodarieId = gospodarieId,
    tratamentId = tratamentId,
    persoanaId = persoanaId,
    programatLa = programatLa.toEpochMilli(),
    programatLocal = programatLocal,
    stare = stare,
    amanatPanaLa = amanatPanaLa?.toEpochMilli(),
    numarAmanari = numarAmanari,
    declansatLa = declansatLa?.toEpochMilli(),
    confirmatLa = confirmatLa?.toEpochMilli(),
    nota = nota,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)
