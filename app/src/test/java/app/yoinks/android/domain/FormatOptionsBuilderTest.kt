package app.yoinks.android.domain

import app.yoinks.android.TestFixtures
import app.yoinks.android.domain.model.AudioQuality
import app.yoinks.android.domain.model.VideoContainer
import app.yoinks.android.domain.model.VideoQuality
import app.yoinks.android.domain.usecase.FormatOptionsBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatOptionsBuilderTest {

    private val youtube = TestFixtures.info("youtube.json")

    @Test fun `lists only resolutions the source offers, best first`() {
        val options = FormatOptionsBuilder.build(youtube, VideoContainer.MP4)
        assertEquals(listOf(2160, 1440, 1080, 720, 480, 360, 240, 144), options.video.map { it.resolution })
        assertTrue(options.video.first().isBest)
        assertEquals("Best · 2160p", options.video.first().label)
        assertEquals("4K", options.video.first().qualityBadge)
        assertTrue(options.video.drop(1).none { it.isBest })
    }

    @Test fun `mp4 prefers h264 with aac and sums sizes`() {
        val p1080 = FormatOptionsBuilder.build(youtube, VideoContainer.MP4).video.first { it.resolution == 1080 }
        assertEquals("avc1.640028", p1080.videoCodec)
        assertEquals("mp4a.40.2", p1080.audioCodec)
        assertTrue(p1080.needsMerge)
        assertEquals(5_500_000L + 162_000L, p1080.estimatedBytes)
    }

    @Test fun `mp4 at 4k falls back to mp4 container codec when no h264 exists`() {
        val p2160 = FormatOptionsBuilder.build(youtube, VideoContainer.MP4).video.first()
        assertEquals("av01.0.12M.08", p2160.videoCodec)
        assertEquals(15_000_000L + 162_000L, p2160.estimatedBytes)
    }

    @Test fun `mkv takes highest bitrate and estimates missing size from bitrate`() {
        val p2160 = FormatOptionsBuilder.build(youtube, VideoContainer.MKV).video.first()
        assertEquals("vp9", p2160.videoCodec)
        assertEquals("opus", p2160.audioCodec)
        // 18000 kbps * 10 s / 8 = 22.5 MB, + opus 177 KB
        assertEquals(22_500_000L + 177_000L, p2160.estimatedBytes)
    }

    @Test fun `vertical video is labelled by its short side`() {
        val options = FormatOptionsBuilder.build(TestFixtures.info("tiktok.json"), VideoContainer.MP4)
        assertEquals(listOf(1080, 720, 576), options.video.map { it.resolution })
        assertEquals(listOf(1920, 1280, 1024), options.video.map { it.height })
        assertFalse(options.video.first().needsMerge)
        assertEquals(2_000_000L, options.video.first().estimatedBytes)
    }

    @Test fun `unknown sizes stay unknown`() {
        val tiktok720 = FormatOptionsBuilder.build(TestFixtures.info("tiktok.json"), VideoContainer.MP4).video.first { it.resolution == 720 }
        assertNull(tiktok720.estimatedBytes)
    }

    @Test fun `audio-only source has no video options`() {
        val options = FormatOptionsBuilder.build(TestFixtures.info("soundcloud.json"), VideoContainer.MP4)
        assertTrue(options.video.isEmpty())
        assertEquals(128, options.sourceAudioKbps)
        assertEquals(listOf(AudioQuality.BEST, AudioQuality.K128), options.audio.map { it.quality })
    }

    @Test fun `mp3 bitrates are capped by source quality`() {
        val options = FormatOptionsBuilder.build(youtube, VideoContainer.MP4)
        assertEquals(141, options.sourceAudioKbps)
        assertEquals(listOf(AudioQuality.BEST, AudioQuality.K128), options.audio.map { it.quality })
        assertTrue(FormatOptionsBuilder.allowedBitrate(AudioQuality.K320, 256))
        assertTrue(FormatOptionsBuilder.allowedBitrate(AudioQuality.K192, 160))
        assertFalse(FormatOptionsBuilder.allowedBitrate(AudioQuality.K256, 160))
        assertTrue(FormatOptionsBuilder.allowedBitrate(AudioQuality.K320, null))
    }

    @Test fun `mp3 size estimate from duration`() {
        val k128 = FormatOptionsBuilder.build(youtube, VideoContainer.MP4).audio.first { it.quality == AudioQuality.K128 }
        assertEquals(160_000L, k128.estimatedBytes) // 10 s * 128 kbps / 8
    }

    @Test fun `unknown audio bitrate offers all mp3 qualities`() {
        val options = FormatOptionsBuilder.build(TestFixtures.info("playlist.json"), VideoContainer.MP4)
        assertEquals(AudioQuality.entries.toList(), options.audio.map { it.quality })
        assertEquals(listOf(720, 270), options.video.map { it.resolution })
    }

    @Test fun `default video quality picks exact, then closest lower`() {
        val video = FormatOptionsBuilder.build(youtube, VideoContainer.MP4).video
        assertEquals(2160, FormatOptionsBuilder.defaultVideo(video, VideoQuality.BEST)?.resolution)
        assertEquals(720, FormatOptionsBuilder.defaultVideo(video, VideoQuality.P720)?.resolution)
        val tiktok = FormatOptionsBuilder.build(TestFixtures.info("tiktok.json"), VideoContainer.MP4).video
        assertEquals(576, FormatOptionsBuilder.defaultVideo(tiktok, VideoQuality.P480)?.resolution)
        assertEquals(1080, FormatOptionsBuilder.defaultVideo(tiktok, VideoQuality.P1440)?.resolution)
        assertEquals(576, FormatOptionsBuilder.defaultVideo(tiktok, VideoQuality.P360)?.resolution)
    }

    @Test fun `default audio quality falls back to nearest available`() {
        val audio = FormatOptionsBuilder.build(youtube, VideoContainer.MP4).audio
        assertEquals(AudioQuality.K128, FormatOptionsBuilder.defaultAudio(audio, AudioQuality.K320)?.quality)
        assertEquals(AudioQuality.BEST, FormatOptionsBuilder.defaultAudio(audio, AudioQuality.BEST)?.quality)
    }
}
