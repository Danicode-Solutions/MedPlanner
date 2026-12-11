package com.medplanner.ui.azi

import android.os.SystemClock
import com.medplanner.data.db.proiectie.DozaCuContext
import com.medplanner.domain.model.StareDoza
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Cu cat timp inainte de ora programata apare butonul „Am luat" direct pe card.
 *
 * O ora, nu toata ziua: la 09:00, un „Am luat" pe doza de la 20:00 ar fi o
 * greseala de deget, nu o intentie — si ar marca fals o doza care inca nu s-a
 * luat. Dozele de mai tarziu se confirma tot din panou, unde e mai greu sa
 * nimeresti din greseala.
 */
const val FEREASTRA_CONFIRMARE_RAPIDA_MINUTE = 60L

/**
 * Cat de veche poate fi o restanta ca sa mai primeasca butonul rapid.
 *
 * „Am luat" rapid scrie ora de ACUM. Pe o doza de acum trei zile asta ar intra
 * in istoric si in raportul pentru medic ca luata cu trei zile intarziere —
 * cand, de fapt, omul voia sa bifeze doza de azi. Restantele mai vechi se
 * rezolva din panou, unde se poate alege ora la care s-a luat.
 */
const val VECHIME_MAXIMA_RESTANTA_RAPIDA_ORE = 12L

/** Cat se ignora alt „Am luat" rapid dupa o actiune pe o doza. */
const val PAUZA_DUPA_ACTIUNE_MS = 1_500L

/**
 * Opreste a doua atingere venita imediat dupa o actiune pe o doza.
 *
 * Dupa „Am luat" — rapid de pe card sau din panou — cardul pleaca (sau panoul
 * dispare pe loc), iar sub deget ajunge alt card, poate al altei persoane. O
 * apasare dubla, sau una de „a mers?", l-ar bifa si pe acela. Bifarea nu se
 * poate anula, deci a doua atingere din pauza e ignorata.
 *
 * Nu e stare Compose: nimic de pe ecran nu se schimba din cauza ei.
 */
class GardaAtingeriDuble(
    private val pauzaMs: Long = PAUZA_DUPA_ACTIUNE_MS,
    private val ceas: () -> Long = SystemClock::uptimeMillis,
) {
    private var ultima: Long? = null

    /** O actiune s-a facut acum (din panou): urmatoarea bifare rapida asteapta pauza. */
    fun marcheaza() {
        ultima = ceas()
    }

    /** True daca bifarea rapida poate merge; atunci o si marcheaza. */
    fun permite(): Boolean {
        val acum = ceas()
        val precedenta = ultima
        if (precedenta != null && acum - precedenta < pauzaMs) return false
        ultima = acum
        return true
    }
}

/**
 * Daca doza primeste butonul „Am luat" direct pe card.
 *
 * Se lucreaza cu data si ora, nu doar cu ora: daca ecranul a ramas deschis
 * peste noapte, o doza de ieri de la 08:00 nu are voie sa para „acum" a doua zi
 * la 07:30.
 */
fun poateConfirmaRapid(
    doza: DozaCuContext,
    acum: LocalDateTime,
    esteRestanta: Boolean,
    zona: ZoneId = ZoneId.systemDefault(),
): Boolean {
    if (doza.doza.stare != StareDoza.IN_ASTEPTARE) return false

    val momentul = momentulDozei(doza, zona)

    if (esteRestanta) {
        return !momentul.isBefore(acum.minusHours(VECHIME_MAXIMA_RESTANTA_RAPIDA_ORE))
    }
    return momentul.toLocalDate() == acum.toLocalDate() &&
        !momentul.isAfter(acum.plusMinutes(FEREASTRA_CONFIRMARE_RAPIDA_MINUTE))
}

/**
 * O doza amanata se socoteste de la ora pana la care a fost amanata, nu de la
 * cea programata: amanata de la 08:00 la 15:00, la pranz nu e „acum".
 */
private fun momentulDozei(doza: DozaCuContext, zona: ZoneId): LocalDateTime =
    doza.doza.amanatPanaLa
        ?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), zona) }
        ?: doza.doza.programatLocal

/**
 * Id-urile dozelor care primesc butonul „Am luat" pe card.
 *
 * Pe tratament, doar doza eligibila ([poateConfirmaRapid]) cea mai apropiata de
 * „acum" il pastreaza. Altfel, la 19:30, restanta de la 08:00 si doza de la 20:00 ar avea
 * amandoua „Am luat", iar cine tocmai a luat pastila de seara ar bifa-o pe cea
 * de dimineata (scrisa ca luata la 19:30) si ar lasa-o in asteptare pe cea de
 * seara: risc de doza dubla. Cele fara buton se confirma din panou, unde se
 * alege ora.
 *
 * [restante] sunt dozele din sectiunea de restante; [deAzi] cele din lista zilei,
 * fara restantele deja prezente sus (vezi [grupeFaraRestante]).
 */
fun dozeCuConfirmareRapida(
    restante: List<DozaCuContext>,
    deAzi: List<DozaCuContext>,
    acum: LocalDateTime,
    zona: ZoneId = ZoneId.systemDefault(),
): Set<String> {
    val eligibile = restante.filter { poateConfirmaRapid(it, acum, esteRestanta = true, zona = zona) } +
        deAzi.filter { poateConfirmaRapid(it, acum, esteRestanta = false, zona = zona) }
    return eligibile
        .groupBy { it.doza.tratamentId }
        .values
        .mapTo(HashSet()) { grup ->
            // Cea mai apropiata de „acum", nu cea mai tarzie: la 10:01, restanta de
            // la 10:00 e doza pe care omul tocmai a luat-o, nu cea de la 11:00
            // (care e in fereastra de 60 de minute). La egalitate, cea de mai tarziu.
            grup.sortedByDescending { momentulDozei(it, zona) }
                .minByOrNull { Math.abs(Duration.between(acum, momentulDozei(it, zona)).seconds) }!!
                .doza.id
        }
}
