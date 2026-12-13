package com.medplanner.donatii

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Retine pe telefon ca omul a sustinut aplicatia, ca multumirea sa ramana dupa repornire. */
@Singleton
class MemorieDonatii @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val prefs = context.getSharedPreferences("donatii", Context.MODE_PRIVATE)

    var aSustinut: Boolean
        get() = prefs.getBoolean(CHEIE_A_SUSTINUT, false)
        set(valoare) = prefs.edit().putBoolean(CHEIE_A_SUSTINUT, valoare).apply()

    private companion object {
        const val CHEIE_A_SUSTINUT = "a_sustinut"
    }
}
