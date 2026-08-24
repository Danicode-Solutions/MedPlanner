package com.medplanner.data.sincronizare

import com.medplanner.data.db.entitate.DispozitivEntity
import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.GospodarieEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity

/**
 * Un pachet de randuri care trece prin transport, in oricare directie.
 *
 * `pana` e momentul la care lotul a fost adunat. Confirmarea marcheaza
 * `sincronizatLa` cu aceasta valoare, nu cu „acum": o editare facuta intre
 * adunare si confirmare ar fi altfel declarata trimisa fara sa fi fost.
 */
data class LotSincronizare(
    val persoane: List<PersoanaEntity> = emptyList(),
    val tratamente: List<TratamentEntity> = emptyList(),
    val doze: List<DozaEntity> = emptyList(),
    val miscariStoc: List<MiscareStocEntity> = emptyList(),
    /**
     * Dispozitivele se replica de la faza 3B: `ultimaSincronizare` a fiecarui
     * telefon e singura informatie pe care un ingrijitor o are despre cat de
     * proaspete sunt datele celuilalt.
     */
    val dispozitive: List<DispozitivEntity> = emptyList(),
    val gospodarii: List<GospodarieEntity> = emptyList(),
    val pana: Long = 0L,
    /**
     * Pana unde a citit transportul, in secventa LUI, nu in `modificatLa`.
     *
     * Un cursor calculat din `modificatLa` pierde randuri: cand un telefon
     * retrimite o confirmare veche care a castigat fuziunea, marcajul ei e mai
     * mic decat cursorul celuilalt, deci nu ajunge niciodata. Firestore
     * numeroteaza scrierile cu `updateTime`; transportul fals face la fel, cu un
     * contor. Se completeaza doar la extragere.
     */
    val cursorNou: Long = 0L,
) {
    val esteGol: Boolean
        get() = persoane.isEmpty() && tratamente.isEmpty() && doze.isEmpty() &&
            miscariStoc.isEmpty() && dispozitive.isEmpty() && gospodarii.isEmpty()

    val numarRanduri: Int
        get() = persoane.size + tratamente.size + doze.size + miscariStoc.size +
            dispozitive.size + gospodarii.size
}
