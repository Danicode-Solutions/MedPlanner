package com.medplanner.fixturi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * ViewModel-urile publica `StateFlow` prin `stateIn(viewModelScope, ...)`, iar
 * `viewModelScope` foloseste `Dispatchers.Main`. Fara aceasta regula, testele
 * ar arunca „Module with the Main dispatcher had failed to initialize".
 *
 * `UnconfinedTestDispatcher` ruleaza corutinele imediat, deci starea combinata
 * e disponibila fara avansare manuala de timp virtual.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ReguliDispatcherPrincipal : TestWatcher() {

    private val dispatcher = UnconfinedTestDispatcher()

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
