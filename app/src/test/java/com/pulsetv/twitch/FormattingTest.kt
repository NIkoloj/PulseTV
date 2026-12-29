package com.pulsetv.twitch

import com.pulsetv.twitch.domain.model.formatOnAir
import com.pulsetv.twitch.domain.model.formatThumbnailUrl
import com.pulsetv.twitch.domain.model.formatUptime
import com.pulsetv.twitch.domain.model.formatViewerCount
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class FormattingTest {

    @Test
    fun formatViewerCount_formatsCompactly() {
        assertEquals("42", formatViewerCount(42))
        assertEquals("999", formatViewerCount(999))
        assertEquals("1.5K", formatViewerCount(1_500))
        assertEquals("24.8K", formatViewerCount(24_800))
        assertEquals("1.2M", formatViewerCount(1_200_000))
    }

    @Test
    fun formatThumbnailUrl_replacesDimensionsAndAppendsCacheBucket() {
        val url = formatThumbnailUrl(
            template = "https://static-cdn.jtvnw.net/previews-ttv/live_user_test-{width}x{height}.jpg",
            width = 480,
            height = 270,
            cacheBucket = 999L,
        )
        assertEquals(
            "https://static-cdn.jtvnw.net/previews-ttv/live_user_test-480x270.jpg?t=999",
            url,
        )
    }

    @Test
    fun formatUptime_computesHoursAndMinutes() {
        val now = Instant.parse("2026-12-28T15:30:00Z").toEpochMilli()
        assertEquals("2ч 15м", formatUptime("2026-12-28T13:15:00Z", nowMs = now))
        assertEquals("45м", formatUptime("2026-12-28T14:45:00Z", nowMs = now))
        assertEquals("только что", formatUptime("2026-12-28T15:29:40Z", nowMs = now))
    }

    @Test
    fun formatOnAir_readsAsSentence() {
        val now = Instant.parse("2026-12-28T15:30:00Z").toEpochMilli()
        assertEquals("идёт 2 ч 15 мин", formatOnAir("2026-12-28T13:15:00Z", nowMs = now))
        assertEquals("идёт 2 ч", formatOnAir("2026-12-28T13:30:00Z", nowMs = now))
        assertEquals("идёт 45 мин", formatOnAir("2026-12-28T14:45:00Z", nowMs = now))
        assertEquals("только что начался", formatOnAir("2026-12-28T15:29:40Z", nowMs = now))
        assertEquals("", formatOnAir("не дата", nowMs = now))
    }
}
