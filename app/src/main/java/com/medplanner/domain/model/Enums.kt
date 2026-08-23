package com.medplanner.domain.model

enum class FormaMedicament { PASTILA, CAPSULA, SIROP, PICATURI, INJECTIE, PLASTURE, INHALATOR, ALTA }

enum class RelatieMasa { INDIFERENT, INAINTE_MASA, IN_TIMPUL_MESEI, DUPA_MASA, PE_STOMACUL_GOL }

enum class TiparZile { ZILNIC, ZILE_SAPTAMANA, LA_N_ZILE }

enum class StareDoza { IN_ASTEPTARE, LUATA, SARITA }

enum class MotivStoc { DOZA, APROVIZIONARE, CORECTIE }
