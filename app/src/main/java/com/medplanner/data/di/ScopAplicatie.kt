package com.medplanner.data.di

import android.util.Log
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Scop de coroutine care traieste cat procesul aplicatiei, pentru lucruri care nu apartin unui ecran. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ScopAplicatie

@Module
@InstallIn(SingletonComponent::class)
object ModulScopAplicatie {
    @Provides
    @Singleton
    @ScopAplicatie
    fun scop(): CoroutineScope {
        // Procesul gazduieste si serviciul de alarme: o exceptie necaptata dintr-un
        // launch viitor pe acest scop nu trebuie sa-l opreasca. O logam si mergem mai departe.
        val handler = CoroutineExceptionHandler { _, e ->
            Log.w("MedPlanner", "Exceptie necaptata in scopul aplicatiei", e)
        }
        return CoroutineScope(SupervisorJob() + Dispatchers.Default + handler)
    }
}
