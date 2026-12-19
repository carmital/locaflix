package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.domain.StreamingMode;
import com.locaflix.server.service.HardwareEncoderDetector;
import com.locaflix.server.service.StreamingDecision;
import com.locaflix.server.service.StreamingDecisionService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StreamingDecisionServiceTest {

    private static final long FOUR_MB = 4L * 1024 * 1024;

    @Mock
    private HardwareEncoderDetector hardwareEncoderDetector;

    private StreamingDecisionService service;

    @BeforeEach
    void setUp() {
        final LocaflixMediaProperties properties = new LocaflixMediaProperties(
                List.of(), "./scratch", FOUR_MB, false, 50, "", "https://api.themoviedb.org/3");
        service = new StreamingDecisionService(properties, hardwareEncoderDetector);
    }

    @ParameterizedTest
    @CsvSource({
            "WEB,        true,  mp4,  h264, aac,    DIRECT_PLAY",
            "WEB,        true,  webm, av1,  opus,   DIRECT_PLAY",
            "WEB,        true,  mkv,  h264, dts,    DIRECT_STREAM_REMUX",
            "WEB,        true,  mkv,  hevc, truehd, HLS_TRANSCODE",
            "IOS,        true,  mp4,  hevc, eac3,   DIRECT_PLAY",
            "IOS,        true,  mkv,  hevc, eac3,   DIRECT_STREAM_REMUX",
            "IOS,        true,  mkv,  hevc, truehd, DIRECT_STREAM_REMUX",
            "IOS,        true,  webm, vp9,  opus,   HLS_TRANSCODE",
            "APPLE_TV,   true,  mov,  hevc, ac3,    DIRECT_PLAY",
            "APPLE_TV,   true,  mkv,  hevc, truehd, DIRECT_STREAM_REMUX",
            "ANDROID,    true,  mkv,  hevc, eac3,   DIRECT_PLAY",
            "ANDROID,    true,  mkv,  hevc, truehd, DIRECT_STREAM_REMUX",
            "ANDROID_TV, true,  mkv,  hevc, truehd, DIRECT_PLAY",
            "ANDROID_TV, true,  mkv,  av1,  dts,    DIRECT_PLAY",
            "WEB,        false, mp4,  h264, aac,    HLS_TRANSCODE",
            "ANDROID_TV, false, mkv,  hevc, truehd, HLS_TRANSCODE",
            "APPLE_TV,   false, mp4,  hevc, eac3,   HLS_TRANSCODE"
    })
    void shouldSelectOptimalStreamingTier_whenEvaluatingPlatformNetworkAndCodecs(
            final ClientPlatform platform,
            final boolean isLan,
            final String container,
            final String videoCodec,
            final String audioCodec,
            final StreamingMode expectedMode) {
        // Given
        if (expectedMode == StreamingMode.HLS_TRANSCODE) {
            when(hardwareEncoderDetector.detectBestH264Encoder()).thenReturn(HardwareEncoderDetector.ENCODER_VAAPI);
        }
        final MediaItem item = mediaItem(container, videoCodec, audioCodec);

        // When
        final StreamingDecision decision = service.evaluate(item, platform, isLan);

        // Then
        assertThat(decision.mode()).isEqualTo(expectedMode);
    }

    @Test
    void shouldUse4MbChunkAndRemuxFmp4AndResolveCorrectUrls_whenInspectingDecisionPayloads() {
        // Given
        when(hardwareEncoderDetector.detectBestH264Encoder()).thenReturn(HardwareEncoderDetector.ENCODER_VAAPI);
        final MediaItem hevcMkv = mediaItem("mkv", "hevc", "truehd");

        // When
        final StreamingDecision androidTv = service.evaluate(hevcMkv, ClientPlatform.ANDROID_TV, true);
        final StreamingDecision appleTv = service.evaluate(hevcMkv, ClientPlatform.APPLE_TV, true);
        final StreamingDecision wanWeb = service.evaluate(hevcMkv, ClientPlatform.WEB, false);

        // Then
        assertThat(androidTv).isInstanceOf(StreamingDecision.DirectPlay.class);
        final var directPlay = (StreamingDecision.DirectPlay) androidTv;
        assertThat(directPlay.chunkSizeBytes()).isEqualTo(FOUR_MB);
        assertThat(directPlay.mimeType()).isEqualTo("video/x-matroska");
        assertThat(service.resolveStreamUrl(42L, androidTv)).isEqualTo("/api/v1/media/42/stream");

        assertThat(appleTv).isInstanceOf(StreamingDecision.DirectStreamRemux.class);
        final var remux = (StreamingDecision.DirectStreamRemux) appleTv;
        assertThat(remux.segmentType()).isEqualTo(StreamingDecisionService.SEGMENT_TYPE_FMP4);
        assertThat(remux.targetAudioCodec()).isEqualTo("aac");
        assertThat(service.resolveStreamUrl(42L, appleTv)).isEqualTo("/api/v1/media/42/hls/master.m3u8?mode=remux");

        assertThat(wanWeb).isInstanceOf(StreamingDecision.HlsTranscode.class);
        final var transcode = (StreamingDecision.HlsTranscode) wanWeb;
        assertThat(transcode.hwAccelProfile()).isEqualTo(HardwareEncoderDetector.ENCODER_VAAPI);
        assertThat(service.resolveStreamUrl(42L, wanWeb)).isEqualTo("/api/v1/media/42/hls/master.m3u8?mode=transcode");
    }

    private static MediaItem mediaItem(
            final String container,
            final String videoCodec,
            final String audioCodec) {
        final MediaItem item = new MediaItem();
        item.setContainerFormat(container);
        item.setVideoCodec(videoCodec);
        item.setAudioCodec(audioCodec);
        return item;
    }
}
