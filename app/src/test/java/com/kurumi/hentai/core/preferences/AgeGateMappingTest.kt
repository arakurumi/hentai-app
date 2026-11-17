package com.kurumi.hentai.core.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression guard for the black-screen startup bug: a fresh install has no `age_verified`
 * key, and that must map to `false` (show the gate), never to a permanent "loading" state.
 */
class AgeGateMappingTest {

    private val ageKey = booleanPreferencesKey("age_verified")

    @Test
    fun `missing age flag is unverified`() {
        assertFalse(ageVerifiedFrom(emptyPreferences()))
    }

    @Test
    fun `stored true stays verified`() {
        assertTrue(ageVerifiedFrom(preferencesOf(ageKey to true)))
    }

    @Test
    fun `stored false stays unverified`() {
        assertFalse(ageVerifiedFrom(preferencesOf(ageKey to false)))
    }
}
