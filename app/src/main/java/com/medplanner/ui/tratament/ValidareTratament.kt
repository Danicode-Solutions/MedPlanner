package com.medplanner.ui.tratament

import com.medplanner.domain.model.TiparZile

/**
 * O problema poarta pasul de care apartine, ca asistentul sa poata sari direct
 * acolo. Se returneaza o lista, nu un boolean: pasul 5 afiseaza toate problemele
 * deodata, nu una cate una.
 */
data class ProblemaValidare(
    val pas: PasAsistent,
    val mesaj: String,
)

fun valideaza(stare: StareAsistent): List<ProblemaValidare> = buildList {
    if (stare.persoanaId.isNullOrBlank()) {
        add(ProblemaValidare(PasAsistent.PERSOANA, "Alege persoana."))
    }
    if (stare.denumire.isBlank()) {
        add(ProblemaValidare(PasAsistent.PERSOANA, "Scrie denumirea medicamentului."))
    }
    if (stare.doza.isBlank()) {
        add(ProblemaValidare(PasAsistent.PERSOANA, "Scrie doza, de exemplu „1 pastilă”."))
    }

    when (stare.alegereProgram) {
        AlegereProgram.ORE_FIXE -> {
            if (stare.ore.isEmpty()) {
                add(ProblemaValidare(PasAsistent.PROGRAM, "Adaugă cel puțin o oră."))
            }
            if (stare.tiparZile == TiparZile.ZILE_SAPTAMANA && stare.zileSaptamana.isEmpty()) {
                add(ProblemaValidare(PasAsistent.PROGRAM, "Bifează cel puțin o zi din săptămână."))
            }
            if (stare.tiparZile == TiparZile.LA_N_ZILE && stare.intervalZile < 1) {
                add(ProblemaValidare(PasAsistent.PROGRAM, "Intervalul în zile trebuie să fie cel puțin 1."))
            }
        }

        AlegereProgram.INTERVAL -> {
            if (stare.intervalOre < 1) {
                add(ProblemaValidare(PasAsistent.PROGRAM, "Intervalul în ore trebuie să fie cel puțin 1."))
            }
            if (stare.intervalOre > 24) {
                add(ProblemaValidare(PasAsistent.PROGRAM, "Pentru intervale mai mari de 24 de ore, folosește „la fiecare N zile”."))
            }
        }

        AlegereProgram.LA_NEVOIE -> Unit // ambele limite sunt optionale
    }

    when (stare.alegereTerminare) {
        AlegereTerminare.FARA_TERMEN -> Unit

        AlegereTerminare.LA_DATA -> when {
            stare.dataStop == null ->
                add(ProblemaValidare(PasAsistent.PERIOADA, "Alege data de sfârșit."))
            stare.dataStop.isBefore(stare.dataStart) ->
                add(ProblemaValidare(PasAsistent.PERIOADA, "Data de sfârșit e înaintea celei de start."))
            else -> Unit
        }

        AlegereTerminare.DUPA_N_ZILE -> if ((stare.numarZile ?: 0) < 1) {
            add(ProblemaValidare(PasAsistent.PERIOADA, "Numărul de zile trebuie să fie cel puțin 1."))
        }
    }

    // Stocul e optional, dar daca l-ai completat trebuie sa aiba sens.
    if (stare.stocCurent != null && stare.unitatePeDoza <= 0.0) {
        add(ProblemaValidare(PasAsistent.STOC, "Consumul pe doză trebuie să fie mai mare decât zero."))
    }
    if (stare.stocCurent != null && stare.stocCurent < 0.0) {
        add(ProblemaValidare(PasAsistent.STOC, "Stocul nu poate fi negativ."))
    }
}
