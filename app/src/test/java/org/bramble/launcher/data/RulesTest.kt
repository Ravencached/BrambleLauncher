package org.bramble.launcher.data
import org.junit.Assert.*
import org.junit.Test
class RulesTest {
    @Test fun missingAppsDoNotDestroyOrderOrAutoApproveNewApps() {
        assertEquals(listOf("b", "a"), Rules.visibleApproved(listOf("b", "missing", "a", "b"), setOf("a", "b", "new")))
    }
    @Test fun guessesBackOffAndCapWithoutPermanentLockout() {
        assertEquals(0L, Rules.retryDelayMillis(4)); assertEquals(30_000L, Rules.retryDelayMillis(5))
        assertEquals(60_000L, Rules.retryDelayMillis(6)); assertEquals(900_000L, Rules.retryDelayMillis(100))
        assertEquals(0L, Rules.remainingDelay(100, 200))
    }
    @Test fun pinUsesAsciiDigitsAndMinimumLength() {
        assertTrue(Rules.pinValid("123456")); assertFalse(Rules.pinValid("12345")); assertFalse(Rules.pinValid("abcdef")); assertFalse(Rules.pinValid("１２３４５６"))
    }
}
