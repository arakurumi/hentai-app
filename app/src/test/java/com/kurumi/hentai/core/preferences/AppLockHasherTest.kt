package com.kurumi.hentai.core.preferences

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockHasherTest {

    @Test
    fun `pin verifies only when the digits match`() {
        val credential = AppLockHasher.create(LockType.PIN, "1234")

        assertTrue(AppLockHasher.verify("1234", credential))
        assertFalse(AppLockHasher.verify("4321", credential))
        assertFalse(AppLockHasher.verify("", credential))
    }

    @Test
    fun `pattern verifies only when the sequence matches`() {
        val credential = AppLockHasher.create(LockType.PATTERN, "0-1-2-5")

        assertTrue(AppLockHasher.verify("0-1-2-5", credential))
        assertFalse(AppLockHasher.verify("5-2-1-0", credential))
    }

    @Test
    fun `the same secret gets a different salt each time`() {
        val first = AppLockHasher.create(LockType.PIN, "1234")
        val second = AppLockHasher.create(LockType.PIN, "1234")

        assertFalse(first.salt == second.salt)
        assertFalse(first.hash == second.hash)
        assertTrue(AppLockHasher.verify("1234", first))
        assertTrue(AppLockHasher.verify("1234", second))
    }

    @Test
    fun `a missing credential never verifies`() {
        assertFalse(AppLockHasher.verify("1234", AppLockCredential.None))
    }
}
