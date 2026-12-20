package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.ArtworkType;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.dto.BinaryMediaResource;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.repository.MediaItemRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class ArtworkService {

    public static final MediaType MEDIA_TYPE_SVG = MediaType.parseMediaType("image/svg+xml;charset=UTF-8");
    private static final Duration FRAME_EXTRACTION_TIMEOUT = Duration.ofSeconds(20);
    private static final List<String> IMAGE_EXTENSIONS = List.of(".jpg", ".jpeg", ".png", ".webp");

    private final MediaItemRepository mediaItemRepository;
    private final StructuredSubprocessRunner subprocessRunner;
    private final LocaflixMediaProperties mediaProperties;
    private final LocaflixTranscodeProperties transcodeProperties;

    public BinaryMediaResource loadArtwork(final Long mediaId, final ArtworkType artworkType) {
        final MediaItem item = mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));

        // 1. Check local sidecar image next to the media file
        final Optional<Path> sidecar = findSidecarArtwork(item, artworkType);
        if (sidecar.isPresent()) {
            return toFileResource(sidecar.get());
        }

        // 2. Check cached FFmpeg extracted frame
        final Path cacheFile = resolveCacheFile(mediaId, artworkType);
        if (isNonEmptyFile(cacheFile)) {
            return toFileResource(cacheFile);
        }

        // 3. Attempt representative video frame extraction via FFmpeg
        if (tryExtractRepresentativeFrame(item, artworkType, cacheFile)) {
            return toFileResource(cacheFile);
        }

        // 4. Fallback to crisp dark-cinema SVG artwork
        final byte[] svgBytes = renderFallbackSvg(item, artworkType).getBytes(StandardCharsets.UTF_8);
        return new BinaryMediaResource(new ByteArrayResource(svgBytes), MEDIA_TYPE_SVG, svgBytes.length);
    }

    public String renderFallbackSvg(final MediaItem item, final ArtworkType artworkType) {
        final int width = artworkType.targetWidth();
        final int height = artworkType.targetHeight();
        final String title = escapeXml(item.getTitle() == null || item.getTitle().isBlank() ? "Untitled" : item.getTitle());
        final String year = item.getReleaseYear() != null ? String.valueOf(item.getReleaseYear()) : "";
        final String badge = escapeXml(item.getResolutionBadge() == null ? "HD" : item.getResolutionBadge());
        final String subtitle = year.isEmpty() ? badge : year + " • " + badge;

        return """
                <svg xmlns="http://www.w3.org/2000/svg" width="%d" height="%d" viewBox="0 0 %d %d" role="img" aria-label="%s">
                  <defs>
                    <linearGradient id="bg" x1="0" y1="0" x2="1" y2="1">
                      <stop offset="0%%" stop-color="#0a0a0f"/>
                      <stop offset="60%%" stop-color="#171726"/>
                      <stop offset="100%%" stop-color="#2b0f1b"/>
                    </linearGradient>
                  </defs>
                  <rect width="%d" height="%d" fill="url(#bg)"/>
                  <rect x="24" y="24" width="%d" height="%d" rx="12" fill="none" stroke="#e50914" stroke-opacity="0.45" stroke-width="2"/>
                  <text x="50%%" y="47%%" text-anchor="middle" fill="#f8fafc" font-family="system-ui, -apple-system, sans-serif" font-size="%d" font-weight="700">%s</text>
                  <text x="50%%" y="57%%" text-anchor="middle" fill="#94a3b8" font-family="system-ui, -apple-system, sans-serif" font-size="%d" font-weight="500">%s</text>
                </svg>
                """.formatted(
                width, height, width, height, title,
                width, height,
                width - 48, height - 48,
                artworkType == ArtworkType.POSTER ? 34 : 44,
                title,
                artworkType == ArtworkType.POSTER ? 20 : 24,
                subtitle);
    }

    private Optional<Path> findSidecarArtwork(final MediaItem item, final ArtworkType artworkType) {
        final String storedPath = artworkType == ArtworkType.POSTER ? item.getPosterUrl() : item.getBackdropUrl();
        if (storedPath != null && !storedPath.isBlank()
                && !storedPath.startsWith("http://")
                && !storedPath.startsWith("https://")
                && !storedPath.startsWith("/api/")) {
            final Path storedCandidate = Path.of(storedPath).toAbsolutePath().normalize();
            if (isNonEmptyFile(storedCandidate)) {
                return Optional.of(storedCandidate);
            }
        }

        if (item.getFilePath() == null || item.getFilePath().isBlank()) {
            return Optional.empty();
        }
        final Path mediaPath = Path.of(item.getFilePath()).toAbsolutePath().normalize();
        final Path parentDir = mediaPath.getParent();
        if (parentDir == null || !Files.isDirectory(parentDir)) {
            return Optional.empty();
        }

        final String fileName = mediaPath.getFileName().toString();
        final int dotIdx = fileName.lastIndexOf('.');
        final String stem = dotIdx > 0 ? fileName.substring(0, dotIdx) : fileName;

        final List<String> candidateBasenames = artworkType == ArtworkType.POSTER
                ? List.of(stem + "-poster", "poster", "folder", "cover")
                : List.of(stem + "-backdrop", stem + "-fanart", "backdrop", "fanart");

        for (final String base : candidateBasenames) {
            for (final String ext : IMAGE_EXTENSIONS) {
                final Path candidate = parentDir.resolve(base + ext).normalize();
                if (candidate.startsWith(parentDir) && isNonEmptyFile(candidate)) {
                    return Optional.of(candidate);
                }
            }
        }
        return Optional.empty();
    }

    private boolean tryExtractRepresentativeFrame(
            final MediaItem item,
            final ArtworkType artworkType,
            final Path cacheFile) {
        if (item.getFilePath() == null || item.getFilePath().isBlank()) {
            return false;
        }
        final Path mediaFile = Path.of(item.getFilePath()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(mediaFile)) {
            return false;
        }

        try {
            Files.createDirectories(cacheFile.getParent());
        } catch (final IOException ex) {
            log.debug("Unable to create artwork cache dir: {}", ex.getMessage());
            return false;
        }

        final double seekSeconds = item.getDurationSeconds() > 2.0
                ? Math.min(item.getDurationSeconds() * 0.15, 120.0)
                : 0.0;

        final List<String> command = List.of(
                transcodeProperties.ffmpegBinary(),
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-ss", String.format(Locale.ROOT, "%.2f", seekSeconds),
                "-i", mediaFile.toString(),
                "-frames:v", "1",
                "-vf", "scale=" + artworkType.targetWidth() + ":-2",
                "-q:v", "3",
                cacheFile.toString());

        try {
            final SubprocessResult result = subprocessRunner.run(command, FRAME_EXTRACTION_TIMEOUT);
            return result.isSuccess() && isNonEmptyFile(cacheFile);
        } catch (final RuntimeException ex) {
            log.debug("Artwork frame extraction unavailable for mediaId={}: {}", item.getId(), ex.getMessage());
            return false;
        }
    }

    private Path resolveCacheFile(final Long mediaId, final ArtworkType artworkType) {
        final Path artworkRoot = Path.of(mediaProperties.scratchDir())
                .toAbsolutePath()
                .normalize()
                .resolve("artwork")
                .normalize();
        final Path resolved = artworkRoot.resolve("media-" + mediaId + "-" + artworkType.slug() + ".jpg").normalize();
        if (!resolved.startsWith(artworkRoot)) {
            throw new IllegalArgumentException("Invalid artwork cache path");
        }
        return resolved;
    }

    private static BinaryMediaResource toFileResource(final Path file) {
        try {
            final long size = Files.size(file);
            return new BinaryMediaResource(new FileSystemResource(file), detectImageMediaType(file), size);
        } catch (final IOException ex) {
            throw new ResourceNotFoundException("Artwork file unreadable: " + file.getFileName());
        }
    }

    private static MediaType detectImageMediaType(final Path file) {
        final String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".png")) {
            return MediaType.IMAGE_PNG;
        }
        if (name.endsWith(".webp")) {
            return MediaType.parseMediaType("image/webp");
        }
        return MediaType.IMAGE_JPEG;
    }

    private static boolean isNonEmptyFile(final Path file) {
        try {
            return Files.isRegularFile(file) && Files.size(file) > 0L;
        } catch (final IOException _) {
            return false;
        }
    }

    private static String escapeXml(final String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
