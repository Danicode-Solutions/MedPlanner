package com.medplanner.data.mapper

import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.domain.model.Persoana

fun PersoanaEntity.spreDomeniu(): Persoana = Persoana(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = dataNasterii,
    culoare = culoare,
    initiala = initiala,
    note = note,
    medicNume = medicNume,
    medicTelefon = medicTelefon,
    activa = activa,
    dispozitivProprietarId = dispozitivProprietarId,
    escaladareMinute = escaladareMinute,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)

fun Persoana.spreEntitate(): PersoanaEntity = PersoanaEntity(
    id = id,
    gospodarieId = gospodarieId,
    nume = nume,
    dataNasterii = dataNasterii,
    culoare = culoare,
    initiala = initiala,
    note = note,
    medicNume = medicNume,
    medicTelefon = medicTelefon,
    activa = activa,
    dispozitivProprietarId = dispozitivProprietarId,
    escaladareMinute = escaladareMinute,
    creatLa = creatLa,
    modificatLa = modificatLa,
    dispozitivOrigine = dispozitivOrigine,
    sters = sters,
    sincronizatLa = sincronizatLa,
)
