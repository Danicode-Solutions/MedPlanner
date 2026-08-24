package com.medplanner

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.medplanner.data.backup.FormatBackup
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ConfidentialitateTest {

    @Test
    fun `Android nu are voie sa trimita singur baza de date in cloud`() {
        val info = ApplicationProvider.getApplicationContext<Context>().applicationInfo

        // Cu allowBackup="true", Android urca automat baza cu date medicale in
        // Google Drive-ul contului, fara o decizie explicita a utilizatorului.
        // Exportul manual tine decizia la om.
        assertThat(info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP).isEqualTo(0)
    }

    @Test
    fun `versiunea arhivei o urmeaza pe cea a bazei de date`() {
        // Cand se ridica versiunea bazei, se ridica si a arhivei — altfel un
        // backup vechi se citeste intr-o schema care nu-l mai poate primi.
        // Ridicata la 2 in faza 3A, odata cu migrarea 1 → 2.
        assertThat(FormatBackup.VERSIUNE_CURENTA).isEqualTo(2)
    }
}
