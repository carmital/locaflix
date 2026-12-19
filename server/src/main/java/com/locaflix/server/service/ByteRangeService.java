package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.exception.RangeNotSatisfiableException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.HttpRange;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ByteRangeService {

    private final LocaflixMediaProperties mediaProperties;

    public ResourceRegion computeRegion(
            final Resource resource,
            final long contentLength,
            final String rangeHeader) {
        if (contentLength <= 0) {
            throw new RangeNotSatisfiableException("Media file is empty.", 0L);
        }

        final long maxChunkBytes = mediaProperties.directPlayChunkBytes();
        if (rangeHeader == null || rangeHeader.isBlank()) {
            return new ResourceRegion(resource, 0L, Math.min(maxChunkBytes, contentLength));
        }

        final List<HttpRange> ranges;
        try {
            ranges = HttpRange.parseRanges(rangeHeader);
        } catch (final IllegalArgumentException ex) {
            throw new RangeNotSatisfiableException("Malformed Range header: " + rangeHeader, contentLength);
        }

        if (ranges.isEmpty()) {
            return new ResourceRegion(resource, 0L, Math.min(maxChunkBytes, contentLength));
        }

        final HttpRange firstRange = ranges.getFirst();
        final long start;
        final long end;
        try {
            start = firstRange.getRangeStart(contentLength);
            end = firstRange.getRangeEnd(contentLength);
        } catch (final IllegalArgumentException ex) {
            throw new RangeNotSatisfiableException("Byte range out of bounds for contentLength=" + contentLength, contentLength);
        }

        if (start < 0 || start >= contentLength || end < start) {
            throw new RangeNotSatisfiableException(
                    "Requested range " + start + "-" + end + " exceeds length " + contentLength,
                    contentLength);
        }

        final long clampedEnd = Math.min(end, contentLength - 1);
        final long requestedLength = clampedEnd - start + 1;
        final long regionLength = Math.min(maxChunkBytes, requestedLength);
        return new ResourceRegion(resource, start, regionLength);
    }
}
