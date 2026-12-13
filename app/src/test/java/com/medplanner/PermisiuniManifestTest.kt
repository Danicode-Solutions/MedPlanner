package com.medplanner

import android.Manifest
import android.content.ComponentName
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
    fun `aplicatia nu cere acces la internet`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val cerute = info.requestedPermissions.orEmpty().toList()
        assertThat(cerute).doesNotContain(Manifest.permission.INTERNET)
    }

    @Test
    fun `telemetria bibliotecii de plati nu are canal de trimitere`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val serviciu = ComponentName(
            context,
            "com.google.android.datatransport.runtime.backends.TransportBackendDiscovery",
        )
        val metaData = context.packageManager
            .getServiceInfo(serviciu, PackageManager.GET_META_DATA).metaData
        assertThat(metaData?.containsKey("backend:com.google.android.datatransport.cct.CctBackendFactory") ?: false)
            .isFalse()
    }
}
