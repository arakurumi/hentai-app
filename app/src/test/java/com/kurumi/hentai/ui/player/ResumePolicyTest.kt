package com.kurumi.hentai.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ResumePolicyTest {

    @Test
    fun `no saved position starts from zero`() {
        assertEquals(0L, ResumePolicy.startPosition(null, 600_000L))
        assertEquals(0L, ResumePolicy.startPosition(0L, 600_000L))
    }

    @Test
    fun `positions inside the opening seconds start from zero`() {
        assertEquals(0L, ResumePolicy.startPosition(1_500L, 600_000L))
        assertEquals(0L, ResumePolicy.startPosition(2_999L, 600_000L))
    }

    @Test
    fun `mid video position is restored`() {
        assertEquals(120_000L, ResumePolicy.startPosition(120_000L, 600_000L))
    }

    @Test
    fun `finished video restarts from the beginning`() {
        assertEquals(0L, ResumePolicy.startPosition(595_000L, 600_000L))
        assertEquals(0L, ResumePolicy.startPosition(600_000L, 600_000L))
    }

    @Test
    fun `works without a known duration`() {
        assertEquals(0L, ResumePolicy.startPosition(1_000L, 0L))
        assertEquals(45_000L, ResumePolicy.startPosition(45_000L, 0L))
    }
}
