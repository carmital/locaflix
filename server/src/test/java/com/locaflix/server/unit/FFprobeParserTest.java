package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.locaflix.server.domain.HdrFormat;
import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.exception.SubprocessExecutionException;
import com.locaflix.server.service.BasicMediaProbeGateway;
import com.locaflix.server.service.FFprobeOutputParser;
import com.locaflix.server.service.FFprobeService;
import com.locaflix.server.service.StructuredSubprocessRunner;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class FFprobeParserTest {

    private final FFprobeOutputParser parser = new FFprobeOutputParser(new ObjectMapper());

    @Mock
    private StructuredSubprocessRunner subprocessRunner;

    @Test
    void shouldParse4kHevcHdr10TrueHdMkvWithEmbeddedSubtitles_whenValidFfprobeJsonProvided() {
        // Given
        final String json = """
                {
                  "streams": [
                    {
                      "index": 0,
                      "codec_name": "hevc",
                      "codec_type": "video",
                      "profile": "Main 10",
                      "width": 3840,
                      "height": 2160,
                      "color_transfer": "smpte2084",
                      "color_primaries": "bt2020"
                    },
                    {
                      "index": 1,
                      "codec_name": "truehd",
                      "codec_type": "audio",
                      "channels": 8
                    },
                    {
                      "index": 2,
                      "codec_name": "subrip",
                      "codec_type": "subtitle",
                      "tags": { "language": "eng", "title": "English (SDH)" }
                    },
                    {
                      "index": 3,
                      "codec_name": "subrip",
                      "codec_type": "subtitle",
                      "tags": { "language": "spa" }
                    }
                  ],
                  "format": {
                    "format_name": "matroska,webm",
                    "duration": "9324.512",
                    "bit_rate": "45120000",
                    "size": "52590000000"
                  }
                }
                """;

        // When
        final MediaProbeResult result = parser.parse(json, Path.of("Dune.2021.2160p.mkv"));

        // Then
        assertThat(result.containerFormat()).isEqualTo("mkv");
        assertThat(result.videoCodec()).isEqualTo("hevc");
        assertThat(result.hdrFormat()).isEqualTo(HdrFormat.HDR10);
        assertThat(result.audioCodec()).isEqualTo("truehd");
        assertThat(result.audioChannels()).isEqualTo(8);
        assertThat(result.width()).isEqualTo(3840);
        assertThat(result.height()).isEqualTo(2160);
        assertThat(result.resolutionBadge()).isEqualTo("4K Ultra HD");
        assertThat(result.durationSeconds()).isEqualTo(9324.512);
        assertThat(result.bitrateBps()).isEqualTo(45_120_000L);
        assertThat(result.embeddedSubtitles()).hasSize(2);
        assertThat(result.embeddedSubtitles().get(0).languageCode()).isEqualTo("eng");
        assertThat(result.embeddedSubtitles().get(0).label()).isEqualTo("English (SDH)");
        assertThat(result.embeddedSubtitles().get(1).label()).isEqualTo("SPA");
    }

    @Test
    void shouldDetectDolbyVisionAnd1080pMp4_whenSideDataPresentOrStandardSdr() {
        // Given
        final String dvJson = """
                {
                  "streams": [
                    {
                      "index": 0,
                      "codec_name": "hvc1",
                      "codec_type": "video",
                      "width": 3840,
                      "height": 2160,
                      "side_data_list": [
                        { "side_data_type": "DOVI configuration record" }
                      ]
                    },
                    {
                      "index": 1,
                      "codec_name": "eac3",
                      "codec_type": "audio",
                      "channels": 6
                    }
                  ],
                  "format": { "format_name": "mov,mp4,m4a,3gp,3g2,mj2", "duration": "3600.0", "bit_rate": "18000000" }
                }
                """;
        final String sdrMp4Json = """
                {
                  "streams": [
                    { "index": 0, "codec_name": "h264", "codec_type": "video", "width": 1920, "height": 1080 },
                    { "index": 1, "codec_name": "aac", "codec_type": "audio", "channels": 2 }
                  ],
                  "format": { "format_name": "mov,mp4,m4a,3gp,3g2,mj2", "duration": "7200.0", "bit_rate": "6500000" }
                }
                """;

        // When
        final MediaProbeResult dvResult = parser.parse(dvJson, Path.of("Severance.mp4"));
        final MediaProbeResult sdrResult = parser.parse(sdrMp4Json, Path.of("Inception.mp4"));

        // Then
        assertThat(dvResult.videoCodec()).isEqualTo("hevc");
        assertThat(dvResult.hdrFormat()).isEqualTo(HdrFormat.DOLBY_VISION);
        assertThat(dvResult.containerFormat()).isEqualTo("mp4");

        assertThat(sdrResult.videoCodec()).isEqualTo("h264");
        assertThat(sdrResult.hdrFormat()).isEqualTo(HdrFormat.SDR);
        assertThat(sdrResult.resolutionBadge()).isEqualTo("1080p");
        assertThat(sdrResult.audioCodec()).isEqualTo("aac");
    }

    @Test
    void shouldFallbackGracefully_whenFfprobeSubprocessIsUnavailable() {
        // Given
        when(subprocessRunner.run(any(), any()))
                .thenThrow(new SubprocessExecutionException("ffprobe not found"));
        final FFprobeService service = new FFprobeService(subprocessRunner, parser, new BasicMediaProbeGateway());

        // When
        final MediaProbeResult result = service.probe(Path.of("Inception.2010.2160p.HEVC.HDR10.mkv"));

        // Then
        assertThat(result.containerFormat()).isEqualTo("mkv");
        assertThat(result.videoCodec()).isEqualTo("hevc");
        assertThat(result.hdrFormat()).isEqualTo(HdrFormat.HDR10);
        assertThat(result.resolutionBadge()).isEqualTo("4K Ultra HD");
    }
}
