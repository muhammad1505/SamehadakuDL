package app.samehadaku.dl.data.autocheck

import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoCheckGateTest {

    @Test
    fun `only one check can enter until the gate is released`() {
        assertTrue(AutoCheckGate.tryEnter())
        try {
            assertFalse(AutoCheckGate.tryEnter())
        } finally {
            AutoCheckGate.exit()
        }

        assertTrue(AutoCheckGate.tryEnter())
        AutoCheckGate.exit()
    }

    @Test
    fun `await idle returns after the running check releases the gate`() = runBlocking {
        assertTrue(AutoCheckGate.tryEnter())
        val release = async {
            delay(50)
            AutoCheckGate.exit()
        }
        assertTrue(AutoCheckGate.awaitIdle(timeoutMillis = 2_000))
        release.await()
        assertFalse(AutoCheckGate.isRunning)
    }

    @Test
    fun `await idle gives up while the check is still running`() = runBlocking {
        assertTrue(AutoCheckGate.tryEnter())
        try {
            assertFalse(AutoCheckGate.awaitIdle(timeoutMillis = 30))
            assertTrue(AutoCheckGate.isRunning)
        } finally {
            AutoCheckGate.exit()
        }
    }
}
