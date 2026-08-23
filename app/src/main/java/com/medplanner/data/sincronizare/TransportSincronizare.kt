package com.medplanner.data.sincronizare

/**
 * Cum ajung randurile de la un telefon la altul.
 *
 * Interfata e tot ce cunoaste restul aplicatiei despre sincronizare. Firestore
 * intra in faza 3C ca implementare; pana atunci, un fals lipeste doua baze in
 * memorie si toata logica de convergenta se verifica pe JVM, fara retea.
 */
interface TransportSincronizare {

    /** Trimite randurile modificate local. */
    suspend fun impinge(lot: LotSincronizare)

    /** Aduce randurile schimbate de altcineva dupa `dupaCursor`. */
    suspend fun extrage(dupaCursor: Long): LotSincronizare
}
