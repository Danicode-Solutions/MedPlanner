package com.medplanner.domain.escaladare

import java.time.Instant

/**
 * O doza care ar putea avea nevoie de o alerta catre ingrijitor.
 *
 * „Ar putea", nu „are": la momentul vegherii se verifica din nou starea. Daca
 * intre timp doza a fost confirmata, veghea se stinge fara sa afiseze nimic.
 */
data class CandidatVeghe(
    val dozaId: String,
    val oraEfectiva: Instant,
    val escaladareMinute: Int,
) {
    val vegheLa: Instant get() = oraEfectiva.plusSeconds(escaladareMinute * 60L)
}

/**
 * Prima veghe din viitor — analogul lui `urmatoareaScadenta` pentru alarma de
 * doza, si baza invariantului din MotorVeghe.
 *
 * Ora dozei singura nu decide ordinea: o doza mai devreme cu escaladare de trei
 * ore vine dupa una mai tarzie cu escaladare de cinci minute.
 */
fun urmatoareaVeghe(candidati: List<CandidatVeghe>, acum: Instant): CandidatVeghe? =
    candidati.filter { it.vegheLa.isAfter(acum) }.minByOrNull { it.vegheLa }

/**
 * Veghile a caror ora a venit.
 *
 * Momentul exact conteaza ca scadent, nu ca viitor: cand alarma suna, ea suna
 * PENTRU acel moment, iar o comparatie stricta ar amana-o la infinit.
 */
fun vegheScadente(candidati: List<CandidatVeghe>, acum: Instant): List<CandidatVeghe> =
    candidati.filter { !it.vegheLa.isAfter(acum) }
