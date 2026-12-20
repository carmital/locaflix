package com.locaflix.server.component;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.locaflix.server.config.SecurityConfig;
import com.locaflix.server.controller.HlsController;
import com.locaflix.server.controller.LocaflixHeaders;
import com.locaflix.server.domain.ClientPlatform;
import com.locaflix.server.dto.HlsSegmentResource;
import com.locaflix.server.exception.GlobalExceptionHandler;
import com.locaflix.server.service.HlsStreamingService;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(
        controllers = HlsController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = SecurityConfig.class)
)
@AutoConfigureMockMvc(addFilters = false)
@Import({GlobalExceptionHandler.class, HlsControllerSliceTest.SliceConfig.class})
class HlsControllerSliceTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HlsStreamingService hlsStreamingService;

    @Test
    void shouldServeMasterAndVariantPlaylistsWithAppleMpegUrlMimeType_whenStreamTokenProvided() throws Exception {
        // Given
        final String masterBody = """
                #EXTM3U
                #EXT-X-VERSION:7
                #EXT-X-STREAM-INF:BANDWIDTH=12000000,RESOLUTION=3840x2160,CODECS="hvc1.1.6.L120.90,mp4a.40.2"
                original/index.m3u8?mode=remux&segmentType=fmp4&streamToken=tok-abc
                """;
        final String variantBody = """
                #EXTM3U
                #EXT-X-VERSION:7
                #EXT-X-MAP:URI="init.mp4?mode=remux&segmentType=fmp4&streamToken=tok-abc"
                #EXTINF:3.000,
                segment_00000.m4s?mode=remux&segmentType=fmp4&streamToken=tok-abc
                #EXT-X-ENDLIST
                """;

        when(hlsStreamingService.buildMasterPlaylist(
                eq(7L), eq("remux"), isNull(), eq(ClientPlatform.APPLE_TV), eq(true), eq("tok-abc")))
                .thenReturn(masterBody);
        when(hlsStreamingService.buildVariantPlaylist(
                eq(7L), eq("original"), eq("remux"), eq("fmp4"), eq(ClientPlatform.APPLE_TV), eq(true), eq("tok-abc")))
                .thenReturn(variantBody);

        // When / Then
        mockMvc.perform(get("/api/v1/media/7/hls/master.m3u8")
                        .param("mode", "remux")
                        .param("streamToken", "tok-abc")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "APPLE_TV"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/vnd.apple.mpegurl")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-cache")))
                .andExpect(content().string(containsString("original/index.m3u8?mode=remux&segmentType=fmp4&streamToken=tok-abc")));

        mockMvc.perform(get("/api/v1/media/7/hls/original/index.m3u8")
                        .param("mode", "remux")
                        .param("segmentType", "fmp4")
                        .param("streamToken", "tok-abc")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "APPLE_TV"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("application/vnd.apple.mpegurl")))
                .andExpect(content().string(containsString("init.mp4?mode=remux&segmentType=fmp4&streamToken=tok-abc")));
    }

    @Test
    void shouldServeInitMp4AndMediaSegmentsWithCorrectMimeTypes_whenRequested() throws Exception {
        // Given
        final byte[] initBytes = "ftyp-moov-init".getBytes(StandardCharsets.UTF_8);
        final byte[] m4sBytes = "moof-mdat-seg0".getBytes(StandardCharsets.UTF_8);
        final byte[] tsBytes = "mpegts-sync-seg0".getBytes(StandardCharsets.UTF_8);

        when(hlsStreamingService.loadInitFragment(
                eq(7L), eq("original"), eq("remux"), eq("fmp4"), eq(ClientPlatform.IOS), anyBoolean()))
                .thenReturn(new HlsSegmentResource(
                        new ByteArrayResource(initBytes), HlsStreamingService.MEDIA_TYPE_MP4_INIT, initBytes.length));
        when(hlsStreamingService.loadMediaSegment(
                eq(7L), eq("original"), eq("segment_00000.m4s"), eq("remux"), eq("fmp4"), eq(ClientPlatform.IOS), anyBoolean()))
                .thenReturn(new HlsSegmentResource(
                        new ByteArrayResource(m4sBytes), HlsStreamingService.MEDIA_TYPE_FMP4_SEGMENT, m4sBytes.length));
        when(hlsStreamingService.loadMediaSegment(
                eq(7L), eq("720p"), eq("segment_00000.ts"), eq("transcode"), isNull(), eq(ClientPlatform.WEB), anyBoolean()))
                .thenReturn(new HlsSegmentResource(
                        new ByteArrayResource(tsBytes), HlsStreamingService.MEDIA_TYPE_MPEGTS_SEGMENT, tsBytes.length));

        // When / Then
        mockMvc.perform(get("/api/v1/media/7/hls/original/init.mp4")
                        .param("mode", "remux")
                        .param("segmentType", "fmp4")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "IOS"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("video/mp4")))
                .andExpect(content().bytes(initBytes));

        mockMvc.perform(get("/api/v1/media/7/hls/original/segment_00000.m4s")
                        .param("mode", "remux")
                        .param("segmentType", "fmp4")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "IOS"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("video/iso.segment")))
                .andExpect(content().bytes(m4sBytes));

        mockMvc.perform(get("/api/v1/media/7/hls/720p/segment_00000.ts")
                        .param("mode", "transcode")
                        .header(LocaflixHeaders.HEADER_CLIENT_PLATFORM, "WEB"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("video/mp2t")))
                .andExpect(content().bytes(tsBytes));
    }

    @Test
    void shouldReturn400BadRequest_whenSegmentFilenameIsInvalid() throws Exception {
        // Given
        when(hlsStreamingService.loadMediaSegment(
                eq(7L), eq("720p"), eq("invalid.exe"), isNull(), isNull(), eq(ClientPlatform.WEB), eq(true)))
                .thenThrow(new IllegalArgumentException("Invalid HLS segment filename: invalid.exe"));

        // When / Then
        mockMvc.perform(get("/api/v1/media/7/hls/720p/invalid.exe"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Bad Request"));
    }

    @TestConfiguration
    static class SliceConfig {
        @Bean
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-12-20T00:00:00Z"), ZoneOffset.UTC);
        }
    }
}
