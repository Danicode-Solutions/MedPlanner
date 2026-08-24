package com.medplanner.data.backup

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object FormatBackup {

    /**
     * Urmeaza versiunea bazei de date. Ridicata la 2 odata cu migrarea din 3A.
     *
     * Formatul JSON nu s-a schimbat: gospodariile si dispozitivele nu intra in
     * backup. O gospodarie restaurata pe alt telefon ar duce doua instalari sa
     * creada ca sunt acelasi dispozitiv. Un fisier scris cu versiunea 1 ramane
     * citibil — `decodeaza` refuza doar versiunile mai MARI decat cea curenta.
     */
    const val VERSIUNE_CURENTA = 2

    const val NUME_JSON = "date.json"

    /**
     * Folderul de poze intra in arhiva gol, de la prima versiune. Pozele se
     * implementeaza abia in faza 4; asa, un backup facut acum se restaureaza
     * fara tratament special dupa actualizare.
     */
    const val FOLDER_POZE = "poze/"

    private val json = Json {
        // Un camp in plus dintr-o versiune viitoare, cu aceeasi schema, e o
        // adaugare compatibila — nu un motiv sa refuzam tot fisierul.
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun codeaza(continut: ContinutBackup): String =
        json.encodeToString(ContinutBackup.serializer(), continut)

    /**
     * Versiunea se citeste INAINTE de decodarea completa. Un fisier scris de o
     * versiune viitoare poate avea o forma pe care decodorul de azi n-o
     * intelege; vrem sa spunem „e prea nou", nu sa aruncam o eroare de parsare.
     */
    fun decodeaza(text: String): RezultatCitire = runCatching {
        val obiect = json.parseToJsonElement(text).jsonObject
        val versiune = obiect["versiuneSchema"]?.jsonPrimitive?.int
            ?: return RezultatCitire.Nevalid

        if (versiune > VERSIUNE_CURENTA) return RezultatCitire.PreaNou(versiune)

        RezultatCitire.Bun(json.decodeFromJsonElement(ContinutBackup.serializer(), obiect))
    }.getOrElse { RezultatCitire.Nevalid }
}
