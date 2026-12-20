package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.service.SrtToWebVttConverter;
import org.junit.jupiter.api.Test;

class SrtToWebVttConverterTest {

    private final SrtToWebVttConverter converter = new SrtToWebVttConverter();

    @Test
    void shouldConvertSrtTimestampsAndMultiLineCuesAndStripUtf8Bom_whenValidSrtProvided() {
        // Given
        final String srtWithBomAndCrlf = "\uFEFF1\r\n"
                + "00:00:01,250 --> 00:00:04,500\r\n"
                + "Hello, world!\r\n"
                + "Second line of dialogue.\r\n"
                + "\r\n"
                + "2\r\n"
                + "01:12:09,005 --> 01:12:12,999\r\n"
                + "<i>Whispered line</i>\r\n";

        // When
        final String vtt = converter.convert(srtWithBomAndCrlf);

        // Then
        assertThat(vtt).startsWith("WEBVTT\n\n");
        assertThat(vtt).doesNotContain("\uFEFF");
        assertThat(vtt).doesNotContain("\r");
        assertThat(vtt).contains("00:00:01.250 --> 00:00:04.500\nHello, world!\nSecond line of dialogue.\n");
        assertThat(vtt).contains("01:12:09.005 --> 01:12:12.999\n<i>Whispered line</i>\n");
        assertThat(vtt).doesNotContain("\n1\n00:00:01");
        assertThat(vtt).doesNotContain("\n2\n01:12:09");
    }

    @Test
    void shouldPreserveExistingWebVttHeader_whenInputIsAlreadyWebVtt() {
        // Given
        final String existingVtt = "\uFEFFWEBVTT\r\n\r\n00:00:05.000 --> 00:00:08.000\r\nAlready WebVTT";

        // When
        final String result = converter.convert(existingVtt);

        // Then
        assertThat(result).isEqualTo("WEBVTT\n\n00:00:05.000 --> 00:00:08.000\nAlready WebVTT\n");
    }

    @Test
    void shouldReturnMinimalValidWebVttHeader_whenInputIsBlank() {
        // When
        final String result = converter.convert("   ");

        // Then
        assertThat(result).isEqualTo("WEBVTT\n\n");
    }
}
