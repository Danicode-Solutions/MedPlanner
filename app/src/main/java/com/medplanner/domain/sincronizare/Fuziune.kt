package com.medplanner.domain.sincronizare

import com.medplanner.domain.model.StareDoza

/**
 * Ultima scriere castiga, dupa `modificatLa`.
 *
 * La egalitate perfecta departajeaza `dispozitivOrigine`, cel mai mic
 * lexicografic. Alegerea e arbitrara, dar trebuie sa fie DETERMINISTA:
 * daca fiecare telefon ar alege altfel, si-ar retrimite la nesfarsit versiunea
 * proprie, iar cele doua baze n-ar converge niciodata.
 *
 * Departajarea asta functioneaza doar pentru ca repository-urile rescriu
 * `dispozitivOrigine` la FIECARE salvare, nu doar la creare. Daca ar ramane
 * originea creatorului, doua editari facute pe telefoane diferite in aceeasi
 * milisecunda ar purta amandoua acelasi identificator, n-ar mai fi ce compara,
 * si fiecare telefon ar ramane cu versiunea lui. Cine schimba `salveaza` in
 * repository-uri trebuie sa stie asta.
 *
 * Functia e comutativa — `castigator(a, b) == castigator(b, a)` — si asta e
 * proprietatea de care depinde convergenta. Testul o verifica pe toate perechile.
 */
fun <T : RandSincronizabil> castigator(local: T?, remote: T?): T? {
    if (local == null) return remote
    if (remote == null) return local

    if (local.modificatLa != remote.modificatLa) {
        return if (local.modificatLa > remote.modificatLa) local else remote
    }

    return if (local.dispozitivOrigine <= remote.dispozitivOrigine) local else remote
}

/**
 * Precedenta din spec, sectiunea 15.6: LUATA > SARITA > IN_ASTEPTARE.
 *
 * O stare mai „hotarata" spune ceva ce s-a intamplat; una in asteptare spune
 * doar ca nu s-a intamplat inca nimic — si absenta unei informatii nu are voie
 * sa stearga o informatie.
 */
private fun precedenta(stare: StareDoza): Int = when (stare) {
    StareDoza.LUATA -> 2
    StareDoza.SARITA -> 1
    StareDoza.IN_ASTEPTARE -> 0
}

/**
 * Fuziunea dozelor: starea bate marcajul de timp.
 *
 * Daca telefonul A spune LUATA la 08:05 si B spune IN_ASTEPTARE modificat la
 * 08:07, rezultatul e LUATA. Cu regula generala, aplicatia ar suna din nou
 * pentru o pastila deja inghitita.
 *
 * Intre doua confirmari castiga `confirmatLa` mai devreme: momentul luarii e
 * faptul, momentul scrierii in baza e doar contabilitate.
 */
fun <T : DozaSincronizabila> castigatorDoza(local: T?, remote: T?): T? {
    if (local == null) return remote
    if (remote == null) return local

    val precedentaLocala = precedenta(local.stare)
    val precedentaRemote = precedenta(remote.stare)
    if (precedentaLocala != precedentaRemote) {
        return if (precedentaLocala > precedentaRemote) local else remote
    }

    if (local.stare == StareDoza.LUATA) {
        val confirmatLocal = local.confirmatLa
        val confirmatRemote = remote.confirmatLa
        if (confirmatLocal != null && confirmatRemote != null && confirmatLocal != confirmatRemote) {
            return if (confirmatLocal < confirmatRemote) local else remote
        }
    }

    return castigator(local, remote)
}
