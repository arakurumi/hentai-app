package com.kurumi.hentai.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetryPolicyTest {

    @Test
    fun `gives the player three attempts`() {
        assertTrue(RetryPolicy.shouldRetry(0))
        assertTrue(RetryPolicy.shouldRetry(1))
        assertTrue(RetryPolicy.shouldRetry(2))
        assertFalse(RetryPolicy.shouldRetry(3))
    }

    @Test
    fun `backoff doubles and is capped`() {
        assertEquals(1_000L, RetryPolicy.delayMillis(0))
        assertEquals(2_000L, RetryPolicy.delayMillis(1))
        assertEquals(4_000L, RetryPolicy.delayMillis(2))
        assertEquals(8_000L, RetryPolicy.delayMillis(9))
    }
}
