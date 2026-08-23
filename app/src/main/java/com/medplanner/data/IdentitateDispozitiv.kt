package com.medplanner.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Identitatea locala a instalarii. Ambele valori se genereaza o singura data,
 * la prima pornire, si raman stabile pana la dezinstalare.
 *
 * In faza 1 gospodaria are un singur dispozitiv. In faza 3, `gospodarieId`
 * este inlocuit la intrarea intr-o gospodarie existenta prin cod de invitatie.
 */
interface IdentitateDispozitiv {
    val dispozitivId: String
    val gospodarieId: String
}

@Singleton
class IdentitateDispozitivPref @Inject constructor(
    @ApplicationContext context: Context,
) : IdentitateDispozitiv {

    private val prefs = context.getSharedPreferences("identitate", Context.MODE_PRIVATE)

    override val dispozitivId: String get() = citesteSauCreeaza(CHEIE_DISPOZITIV)
    override val gospodarieId: String get() = citesteSauCreeaza(CHEIE_GOSPODARIE)

    private fun citesteSauCreeaza(cheie: String): String {
        prefs.getString(cheie, null)?.let { return it }
        val nou = UUID.randomUUID().toString()
        prefs.edit().putString(cheie, nou).apply()
        return nou
    }

    private companion object {
        const val CHEIE_DISPOZITIV = "dispozitiv_id"
        const val CHEIE_GOSPODARIE = "gospodarie_id"
    }
}
