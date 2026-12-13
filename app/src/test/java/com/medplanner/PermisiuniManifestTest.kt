package com.medplanner

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PermisiuniManifestTest {
    @Test
    fun `aplicatia nu cere acces la internet si nici starea retelei`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val cerute = info.requestedPermissions.orEmpty().toList()
        assertThat(cerute).doesNotContain(Manifest.permission.INTERNET)
        assertThat(cerute).doesNotContain(Manifest.permission.ACCESS_NETWORK_STATE)
    }
}
