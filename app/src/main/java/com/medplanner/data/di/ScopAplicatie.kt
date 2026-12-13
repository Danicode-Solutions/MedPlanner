package com.medplanner.data.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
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
    fun scop(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
}
