package com.medplanner.data.db.entitate

/**
 * Discriminatori folositi doar pentru aplatizarea tipurilor sigilate din domeniu
 * in coloane SQLite. Nu au corespondent in `domain` si nu trebuie folositi acolo.
 */
enum class TipProgram { PROGRAMAT, INTERVAL, LA_NEVOIE }

enum class TipTerminare { FARA_TERMEN, LA_DATA, DUPA_N_ZILE }

enum class TipEvenimentAlarma {
    ARMATA, DECLANSATA, RATATA_REPARATA, REPROGRAMATA, PORNIRE_SISTEM, SCHIMBARE_FUS
}
