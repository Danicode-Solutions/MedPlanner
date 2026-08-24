package com.medplanner.data.sincronizare

/**
 * Cum ajung randurile de la un telefon la altul.
 *
 * Interfata e tot ce cunoaste restul aplicatiei despre sincronizare. Firestore
 * intra in faza 3C ca implementare; pana atunci, un fals lipeste doua baze in
 * memorie si toata logica de convergenta se verifica pe JVM, fara retea.
 */
interface TransportSincronizare {

    /**
     * Fals cand nu exista inca unde sa se trimita — gospodarie necreata, cont
     * neautentificat, Firebase neconfigurat.
     *
     * Sincronizatorul iese devreme in cazul asta, fara sa atinga outbox-ul, si
     * fara sa ceara o reincercare: nu e o eroare de retea, e o stare in care
     * telefonul chiar n-are cu cine vorbi.
     */
    val esteConfigurat: Boolean get() = true

    /** Trimite randurile modificate local. */
    suspend fun impinge(lot: LotSincronizare)

    /** Aduce randurile schimbate de altcineva dupa `dupaCursor`. */
    suspend fun extrage(dupaCursor: Long): LotSincronizare
}

/**
 * Ce foloseste aplicatia pana in faza 3C.
 *
 * NU tace si NU se preface ca a reusit: o impingere care nu arunca ar face
 * outbox-ul sa marcheze randurile ca trimise, iar modificarile s-ar pierde
 * definitiv. Aruncarea nu se atinge insa niciodata, fiindca `esteConfigurat`
 * e fals si sincronizatorul iese inainte.
 */
@javax.inject.Singleton
class TransportNeconfigurat @javax.inject.Inject constructor() : TransportSincronizare {

    override val esteConfigurat: Boolean get() = false

    override suspend fun impinge(lot: LotSincronizare) =
        error("sincronizarea nu e configurata")

    override suspend fun extrage(dupaCursor: Long): LotSincronizare =
        error("sincronizarea nu e configurata")
}
