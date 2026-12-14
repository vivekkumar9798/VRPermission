package io.github.vivekkumar9798.permission.platform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class RuntimeRequestGateTest {
    private val launched = mutableListOf<String>()

    @Before fun setUp() = RuntimeRequestGate.reset()

    @After fun tearDown() = RuntimeRequestGate.reset()

    @Test fun secondRequestWaitsForFirstResult() {
        RuntimeRequestGate.launch("a") { launched += "a" }
        RuntimeRequestGate.launch("b") { launched += "b" }
        assertEquals(listOf("a"), launched)
        assertTrue(RuntimeRequestGate.isWaiting("b"))
        RuntimeRequestGate.release("a")
        assertEquals(listOf("a", "b"), launched)
    }

    @Test fun cancelledWaiterNeverLaunches() {
        RuntimeRequestGate.launch("a") { launched += "a" }
        RuntimeRequestGate.launch("b") { launched += "b" }
        RuntimeRequestGate.release("b")
        RuntimeRequestGate.release("a")
        assertEquals(listOf("a"), launched)
        assertFalse(RuntimeRequestGate.isWaiting("b"))
    }

    @Test fun sameOwnerCanLaunchAgain() {
        RuntimeRequestGate.launch("a") { launched += "a1" }
        RuntimeRequestGate.launch("a") { launched += "a2" }
        assertEquals(listOf("a1", "a2"), launched)
    }

    @Test fun failedLaunchReleasesGate() {
        try {
            RuntimeRequestGate.launch("a") { throw IllegalStateException() }
        } catch (expected: IllegalStateException) {
        }
        RuntimeRequestGate.launch("b") { launched += "b" }
        assertEquals(listOf("b"), launched)
    }
}
