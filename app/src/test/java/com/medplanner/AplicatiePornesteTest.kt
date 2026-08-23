package com.medplanner

import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AplicatiePornesteTest {

    @Test
    fun `aplicatia porneste si este instanta de MedPlannerApp`() {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        assertThat(app).isInstanceOf(MedPlannerApp::class.java)
    }
}
