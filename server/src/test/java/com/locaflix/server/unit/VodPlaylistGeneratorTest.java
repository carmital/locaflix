package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.TranscodeMode;
import com.locaflix.server.service.StreamingDecisionService;
import com.locaflix.server.service.VodPlaylistGenerator;
import org.junit.jupiter.api.Test;

class VodPlaylistGeneratorTest {

    private final LocaflixTranscodeProperties properties =
            new LocaflixTranscodeProperties(3.0, 60L, 15_000L, 15_000L, 4, "ffmpeg");
    private final VodPlaylistGenerator generator = new VodPlaylistGenerator(properties);

    @Test
    void shouldGenerateExactThreeSecondFmp4VodPlaylistWithInitMapAndStreamToken_whenRemuxing() {
        // Given
        final double durationSeconds = 10.5; // 3.0 + 3.0 + 3.0 + 1.5 = 4 segments

        // When
        final String playlist = generator.generateMediaPlaylist(
                durationSeconds,
                TranscodeMode.REMUX,
                StreamingDecisionService.SEGMENT_TYPE_FMP4,
                "signed-token.abc");

        // Then
        assertThat(playlist).contains("#EXTM3U");
        assertThat(playlist).contains("#EXT-X-VERSION:7");
        assertThat(playlist).contains("#EXT-X-PLAYLIST-TYPE:VOD");
        assertThat(playlist).contains("#EXT-X-TARGETDURATION:4");
        assertThat(playlist).contains("#EXT-X-MAP:URI=\"init.mp4?mode=remux&segmentType=fmp4&streamToken=signed-token.abc\"");
        assertThat(playlist).contains("#EXTINF:3.000,\nsegment_00000.m4s?mode=remux&segmentType=fmp4&streamToken=signed-token.abc");
        assertThat(playlist).contains("#EXTINF:3.000,\nsegment_00002.m4s?mode=remux&segmentType=fmp4&streamToken=signed-token.abc");
        assertThat(playlist).contains("#EXTINF:1.500,\nsegment_00003.m4s?mode=remux&segmentType=fmp4&streamToken=signed-token.abc");
        assertThat(playlist).doesNotContain("segment_00004.m4s");
        assertThat(playlist).endsWith("#EXT-X-ENDLIST\n");
    }

    @Test
    void shouldGenerateMpegTsVodPlaylistWithoutInitMap_whenTranscoding() {
        // Given
        final double durationSeconds = 6.0; // exactly 2 segments

        // When
        final String playlist = generator.generateMediaPlaylist(
                durationSeconds,
                TranscodeMode.TRANSCODE,
                StreamingDecisionService.SEGMENT_TYPE_MPEGTS,
                "tok123");

        // Then
        assertThat(playlist).contains("#EXT-X-VERSION:3");
        assertThat(playlist).doesNotContain("#EXT-X-MAP");
        assertThat(playlist).contains("segment_00000.ts?mode=transcode&segmentType=mpegts&streamToken=tok123");
        assertThat(playlist).contains("segment_00001.ts?mode=transcode&segmentType=mpegts&streamToken=tok123");
        assertThat(playlist).doesNotContain("segment_00002.ts");
    }

    @Test
    void shouldGenerateMasterPlaylistForRemuxOriginalAndAdaptiveTranscodeLadder_whenRequested() {
        // Given
        final MediaItem uhdHevc = new MediaItem();
        uhdHevc.setWidth(3840);
        uhdHevc.setHeight(2160);
        uhdHevc.setBitrateBps(22_000_000L);
        uhdHevc.setVideoCodec("hevc");

        final MediaItem hd720 = new MediaItem();
        hd720.setWidth(1280);
        hd720.setHeight(720);
        hd720.setVideoCodec("h264");

        // When
        final String remuxMaster = generator.generateMasterPlaylist(
                uhdHevc, TranscodeMode.REMUX, StreamingDecisionService.SEGMENT_TYPE_FMP4, "tok-remux");
        final String transcodeMaster = generator.generateMasterPlaylist(
                hd720, TranscodeMode.TRANSCODE, StreamingDecisionService.SEGMENT_TYPE_MPEGTS, "tok-trans");

        // Then
        assertThat(remuxMaster)
                .contains("#EXT-X-VERSION:7")
                .contains("#EXT-X-INDEPENDENT-SEGMENTS")
                .contains("RESOLUTION=3840x2160")
                .contains("hvc1.1.6.L120.90")
                .contains("original/index.m3u8?mode=remux&segmentType=fmp4&streamToken=tok-remux");

        assertThat(transcodeMaster)
                .contains("#EXT-X-VERSION:3")
                .doesNotContain("1080p/index.m3u8")
                .contains("720p/index.m3u8?mode=transcode&segmentType=mpegts&streamToken=tok-trans")
                .contains("480p/index.m3u8?mode=transcode&segmentType=mpegts&streamToken=tok-trans");
    }
}
