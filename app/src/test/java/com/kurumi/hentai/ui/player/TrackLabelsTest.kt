package com.kurumi.hentai.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackLabelsTest {

    @Test
    fun `resolutions map to familiar labels`() {
        assertEquals("2160p", qualityLabelFor(2160, 15_000_000))
        assertEquals("1080p", qualityLabelFor(1080, 5_000_000))
        assertEquals("720p", qualityLabelFor(720, 2_500_000))
        assertEquals("480p", qualityLabelFor(480, 1_200_000))
        assertEquals("360p", qualityLabelFor(360, 800_000))
        assertEquals("144p", qualityLabelFor(144, 300_000))
    }

    @Test
    fun `unknown height falls back to bitrate then auto`() {
        assertEquals("1500 kbps", qualityLabelFor(0, 1_500_000))
        assertEquals("Auto", qualityLabelFor(0, 0))
    }

    @Test
    fun `collapsing keeps one entry per label at the highest bitrate`() {
        val tracks = listOf(
            TrackInfo("720p", height = 720, bitrate = 1_500_000),
            TrackInfo("720p", height = 720, bitrate = 3_000_000),
            TrackInfo("1080p", height = 1080, bitrate = 6_000_000),
            TrackInfo("480p", height = 480, bitrate = 900_000),
        )

        val collapsed = collapseTracks(tracks)

        assertEquals(listOf("1080p", "720p", "480p"), collapsed.map { it.label })
        assertEquals(3_000_000, collapsed.first { it.label == "720p" }.bitrate)
    }
}
