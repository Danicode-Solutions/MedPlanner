package com.medplanner.data.backup

import com.medplanner.data.db.entitate.DozaEntity
import com.medplanner.data.db.entitate.MiscareStocEntity
import com.medplanner.data.db.entitate.PersoanaEntity
import com.medplanner.data.db.entitate.TratamentEntity
import kotlinx.serialization.Serializable

/**
 * Continutul fisierului `date.json` din arhiva.
 *
 * Randurile sterse logic intra si ele: un backup trebuie sa refaca starea exacta,
 * iar `sters = 1` e stare, nu absenta. Jurnalul de alarme NU intra — e diagnostic
 * strict local, se curata la 30 de zile si nu descrie nimic dupa o restaurare.
 */
@Serializable
data class ContinutBackup(
    val versiuneSchema: Int,
    val creatLa: Long,
    val persoane: List<PersoanaEntity>,
    val tratamente: List<TratamentEntity>,
    val doze: List<DozaEntity>,
    val miscariStoc: List<MiscareStocEntity>,

    /**
     * Daca arhiva descrie complet pozele — adica restaurarea ei poate sterge
     * pozele locale pe care nu le contine.
     *
     * Implicit fals, si asta e esential: arhivele scrise inainte de faza 4 nu au
     * campul, deci `ignoreUnknownKeys` il completeaza cu fals si pozele locale
     * supravietuiesc restaurarii. Utilizatorul restaureaza date, nu renunta la
     * poze.
     *
     * Nu se poate deduce din prezenta folderului `poze/` in zip: acesta se scrie
     * gol de la prima versiune, tocmai ca arhivele vechi sa nu ceara tratament
     * special. Prezenta lui nu distinge „n-am poze" de „nu stiu ce-s pozele".
     */
    val pozeIncluse: Boolean = false,
)

sealed interface RezultatCitire {
    data class Bun(val continut: ContinutBackup) : RezultatCitire
    data class PreaNou(val versiuneGasita: Int) : RezultatCitire
    data object Nevalid : RezultatCitire
}
