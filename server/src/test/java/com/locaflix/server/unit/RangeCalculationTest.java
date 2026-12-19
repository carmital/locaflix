package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.exception.RangeNotSatisfiableException;
import com.locaflix.server.service.ByteRangeService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;

class RangeCalculationTest {

    private static final long FOUR_MB = 4L * 1024 * 1024;
    private static final long TEN_MB = 10L * 1024 * 1024;

    private final ByteRangeService byteRangeService = new ByteRangeService(
            new LocaflixMediaProperties(List.of(), "./scratch", FOUR_MB, false, 50, "", "https://api.themoviedb.org/3"));
    private final Resource dummyResource = new ByteArrayResource(new byte[16]);

    @Test
    void shouldClampTo4MbFromStart_whenRangeHeaderIsMissing() {
        // Given / When
        final ResourceRegion region = byteRangeService.computeRegion(dummyResource, TEN_MB, null);

        // Then
        assertThat(region.getPosition()).isEqualTo(0L);
        assertThat(region.getCount()).isEqualTo(FOUR_MB);
    }

    @Test
    void shouldReturnRequestedWindowCappedAt4Mb_whenOpenEndedOrLargeRangeProvided() {
        // Given / When
        final ResourceRegion openStart = byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=0-");
        final ResourceRegion midRange = byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=1048576-2097151");
        final ResourceRegion largeRange = byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=1000-9000000");

        // Then
        assertThat(openStart.getPosition()).isEqualTo(0L);
        assertThat(openStart.getCount()).isEqualTo(FOUR_MB);

        assertThat(midRange.getPosition()).isEqualTo(1_048_576L);
        assertThat(midRange.getCount()).isEqualTo(1_048_576L);

        assertThat(largeRange.getPosition()).isEqualTo(1000L);
        assertThat(largeRange.getCount()).isEqualTo(FOUR_MB);
    }

    @Test
    void shouldReturnExactRemainingBytes_whenRequestingNearEndOfFile() {
        // Given
        final long tailStart = TEN_MB - 500_000L;

        // When
        final ResourceRegion region = byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=" + tailStart + "-");

        // Then
        assertThat(region.getPosition()).isEqualTo(tailStart);
        assertThat(region.getCount()).isEqualTo(500_000L);
    }

    @Test
    void shouldThrowRangeNotSatisfiable_whenRangeExceedsLengthOrIsMalformed() {
        // Given / When / Then
        assertThatThrownBy(() -> byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=" + TEN_MB + "-"))
                .isInstanceOf(RangeNotSatisfiableException.class)
                .extracting("contentLength")
                .isEqualTo(TEN_MB);

        assertThatThrownBy(() -> byteRangeService.computeRegion(dummyResource, TEN_MB, "bytes=not-a-range"))
                .isInstanceOf(RangeNotSatisfiableException.class);

        assertThatThrownBy(() -> byteRangeService.computeRegion(dummyResource, 0L, "bytes=0-"))
                .isInstanceOf(RangeNotSatisfiableException.class);
    }
}
