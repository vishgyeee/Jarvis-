package com.jarvis.core.dispatch

import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertSame
import org.junit.Test

class AppDispatchersTest {

    @Test
    fun productionDispatchersUseDedicatedCoroutineContexts() {
        val dispatchers: AppDispatchers = DefaultAppDispatchers()

        assertSame(Dispatchers.Main, dispatchers.main)
        assertSame(Dispatchers.IO, dispatchers.io)
        assertSame(Dispatchers.Default, dispatchers.computation)
    }
}
