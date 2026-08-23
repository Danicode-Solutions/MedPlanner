package com.medplanner.data

import com.medplanner.data.sincronizare.LotSincronizare
import com.medplanner.data.sincronizare.TransportSincronizare

/**
 * Transport in memorie, pentru testarea unui singur dispozitiv.
 *
 * Retine ce s-a impins, ca testele sa poata verifica nu doar starea finala, ci
 * si ca nu s-a trimis inutil. `esueazaLa…` simuleaza reteaua care cade la
 * mijlocul unei runde.
 *
 * `extrage` ignora `dupaCursor` deliberat: testele de aici pun exact lotul pe
 * care vor sa-l vada aplicat. Filtrarea dupa cursor e responsabilitatea
 * transportului real, verificata separat cu CloudFals.
 *
 * Pentru testul cu doua dispozitive exista `CloudFals`, care leaga doua baze si
 * atribuie secvente ca Firestore.
 */
class TransportFals : TransportSincronizare {

    val impinse = mutableListOf<LotSincronizare>()
    var deExtras: LotSincronizare = LotSincronizare()
    var esueazaLaImpingere = false
    var esueazaLaExtragere = false

    override suspend fun impinge(lot: LotSincronizare) {
        if (esueazaLaImpingere) error("retea cazuta la impingere")
        impinse += lot
    }

    override suspend fun extrage(dupaCursor: Long): LotSincronizare {
        if (esueazaLaExtragere) error("retea cazuta la extragere")
        return deExtras
    }
}
