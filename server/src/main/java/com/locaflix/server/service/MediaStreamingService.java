package com.locaflix.server.service;

import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.dto.DirectPlayResource;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MediaStreamingService {

    private final MediaItemRepository mediaItemRepository;
    private final ByteRangeService byteRangeService;
    private final ContentAccessPolicy contentAccessPolicy;

    public DirectPlayResource prepareDirectPlayStream(final Long mediaId, final String rangeHeader) {
        final MediaLocation location = loadMediaLocation(mediaId);
        final Path filePath = location.filePath();
        if (!Files.isRegularFile(filePath)) {
            log.warn("Media file missing on disk mediaId={} path={}", mediaId, filePath);
            throw new ResourceNotFoundException("Media file not found on storage for mediaId=" + mediaId);
        }

        final long contentLength;
        try {
            contentLength = Files.size(filePath);
        } catch (final IOException ex) {
            throw new UncheckedIOException("Unable to determine file size for mediaId=" + mediaId, ex);
        }

        final Resource resource = new FileSystemResource(filePath);
        final ResourceRegion region = byteRangeService.computeRegion(resource, contentLength, rangeHeader);
        final MediaType contentType = MediaType.parseMediaType(
                StreamingDecisionService.resolveMimeType(location.containerFormat()));

        return new DirectPlayResource(region, contentType, contentLength);
    }

    @Transactional(readOnly = true)
    protected MediaLocation loadMediaLocation(final Long mediaId) {
        final MediaItem item = mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
        contentAccessPolicy.assertCurrentUserCanAccess(item);
        return new MediaLocation(Path.of(item.getFilePath()).toAbsolutePath().normalize(), item.getContainerFormat());
    }

    protected record MediaLocation(Path filePath, String containerFormat) {}
}
