package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.dto.EnrichedMetadata;
import com.locaflix.server.dto.MediaProbeResult;
import com.locaflix.server.dto.NfoMetadata;
import com.locaflix.server.dto.ParsedMediaFilename;
import com.locaflix.server.dto.ScannedMediaCandidate;
import com.locaflix.server.dto.ScannedMediaCandidateBuilder;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Gatherers;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class FolderScannerService {

    private static final List<String> POSTER_FILENAMES = List.of("poster.jpg", "poster.jpeg", "poster.png", "folder.jpg");
    private static final List<String> BACKDROP_FILENAMES = List.of("backdrop.jpg", "backdrop.jpeg", "fanart.jpg", "backdrop.png");

    private final LocaflixMediaProperties mediaProperties;
    private final MediaFilenameParser filenameParser;
    private final NfoMetadataParser nfoMetadataParser;
    private final MetadataEnricher metadataEnricher;
    private final MediaProbeGateway mediaProbeGateway;
    private final MediaPersistenceService mediaPersistenceService;

    public int scanConfiguredLibraries() {
        final List<Path> roots = mediaProperties.libraryPaths().stream()
                .filter(path -> path != null && !path.isBlank())
                .map(path -> Path.of(path).toAbsolutePath().normalize())
                .toList();
        return scanDirectories(roots);
    }

    public int scanDirectories(final List<Path> libraryRoots) {
        final List<ScannedMediaCandidate> candidates = new ArrayList<>();
        for (final Path root : libraryRoots) {
            final Path normalizedRoot = root.toAbsolutePath().normalize();
            if (!Files.isDirectory(normalizedRoot)) {
                log.debug("Skipping non-existent media directory path={}", normalizedRoot);
                continue;
            }
            candidates.addAll(discoverInRoot(normalizedRoot));
        }

        if (candidates.isEmpty()) {
            return 0;
        }

        // Persist in bounded batches using Java 25 Stream Gatherers so SQLite WAL write locks stay short
        final int batchSize = mediaProperties.scanBatchSize();
        return candidates.stream()
                .gather(Gatherers.windowFixed(batchSize))
                .mapToInt(mediaPersistenceService::persistBatch)
                .sum();
    }

    public boolean scanSingleFile(final Path rootDir, final Path candidateFile) {
        final Path normalizedRoot = rootDir.toAbsolutePath().normalize();
        final Path normalizedFile = candidateFile.toAbsolutePath().normalize();
        if (!isPathWithinRoot(normalizedRoot, normalizedFile)) {
            log.warn("Rejected file outside configured root root={} file={}", normalizedRoot, normalizedFile);
            return false;
        }
        if (!Files.isRegularFile(normalizedFile) || !filenameParser.isSupportedVideoFile(normalizedFile)) {
            return false;
        }
        final Optional<ScannedMediaCandidate> candidate = inspectMediaFile(normalizedRoot, normalizedFile);
        if (candidate.isEmpty()) {
            return false;
        }
        return mediaPersistenceService.persistBatch(List.of(candidate.get())) > 0;
    }

    private List<ScannedMediaCandidate> discoverInRoot(final Path normalizedRoot) {
        final List<ScannedMediaCandidate> discovered = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(normalizedRoot)) {
            final List<Path> videoFiles = walk
                    .map(path -> path.toAbsolutePath().normalize())
                    .filter(path -> isPathWithinRoot(normalizedRoot, path))
                    .filter(Files::isRegularFile)
                    .filter(filenameParser::isSupportedVideoFile)
                    .sorted()
                    .toList();

            for (final Path videoFile : videoFiles) {
                inspectMediaFile(normalizedRoot, videoFile).ifPresent(discovered::add);
            }
        } catch (final IOException ex) {
            log.warn("Error scanning media directory path={}: {}", normalizedRoot, ex.getMessage());
        }
        return discovered;
    }

    private Optional<ScannedMediaCandidate> inspectMediaFile(final Path root, final Path videoFile) {
        try {
            final long fileSize = Files.size(videoFile);
            final ParsedMediaFilename parsed = filenameParser.parse(videoFile);
            final MediaProbeResult probe = mediaProbeGateway.probe(videoFile);
            final NfoMetadata itemNfo = findItemNfo(videoFile).flatMap(nfoMetadataParser::parse).orElse(null);
            final NfoMetadata seriesNfo = findSeriesNfo(root, videoFile).flatMap(nfoMetadataParser::parse).orElse(null);
            final EnrichedMetadata enriched = metadataEnricher.isEnabled()
                    ? metadataEnricher.enrich(parsed).orElse(null)
                    : null;

            final Path parentDir = videoFile.getParent();
            final String posterUrl = findSidecarArtwork(root, parentDir, POSTER_FILENAMES).orElse(null);
            final String backdropUrl = findSidecarArtwork(root, parentDir, BACKDROP_FILENAMES).orElse(null);
            final List<ScannedMediaCandidate.ExternalSubtitleCandidate> subtitles = discoverSidecarSubtitles(videoFile);

            return Optional.of(ScannedMediaCandidateBuilder.builder()
                    .absoluteFilePath(videoFile)
                    .fileSizeBytes(fileSize)
                    .parsedFilename(parsed)
                    .nfoMetadata(itemNfo)
                    .seriesNfoMetadata(seriesNfo)
                    .enrichedMetadata(enriched)
                    .probeResult(probe)
                    .posterUrl(posterUrl)
                    .backdropUrl(backdropUrl)
                    .externalSubtitles(subtitles)
                    .build());
        } catch (final IOException ex) {
            log.warn("Failed to inspect media file path={}: {}", videoFile, ex.getMessage());
            return Optional.empty();
        }
    }

    private Optional<Path> findItemNfo(final Path videoFile) {
        final Path parent = videoFile.getParent();
        if (parent == null) {
            return Optional.empty();
        }
        final String baseName = MediaFilenameParser.stripExtension(videoFile.getFileName().toString());
        final Path matchingNfo = parent.resolve(baseName + ".nfo");
        if (Files.isRegularFile(matchingNfo)) {
            return Optional.of(matchingNfo);
        }
        final Path movieNfo = parent.resolve("movie.nfo");
        if (Files.isRegularFile(movieNfo)) {
            return Optional.of(movieNfo);
        }
        return Optional.empty();
    }

    private Optional<Path> findSeriesNfo(final Path root, final Path videoFile) {
        Path current = videoFile.getParent();
        while (current != null && isPathWithinRoot(root, current)) {
            final Path tvShowNfo = current.resolve("tvshow.nfo");
            if (Files.isRegularFile(tvShowNfo)) {
                return Optional.of(tvShowNfo);
            }
            if (current.equals(root)) {
                break;
            }
            current = current.getParent();
        }
        return Optional.empty();
    }

    private Optional<String> findSidecarArtwork(
            final Path root,
            final Path startDir,
            final List<String> candidateNames) {
        Path current = startDir;
        while (current != null && isPathWithinRoot(root, current)) {
            for (final String fileName : candidateNames) {
                final Path artwork = current.resolve(fileName);
                if (Files.isRegularFile(artwork)) {
                    return Optional.of(artwork.toAbsolutePath().normalize().toUri().toString());
                }
            }
            if (current.equals(root)) {
                break;
            }
            current = current.getParent();
        }
        return Optional.empty();
    }

    private List<ScannedMediaCandidate.ExternalSubtitleCandidate> discoverSidecarSubtitles(final Path videoFile) {
        final Path parent = videoFile.getParent();
        if (parent == null || !Files.isDirectory(parent)) {
            return List.of();
        }
        final String videoBaseName = MediaFilenameParser.stripExtension(videoFile.getFileName().toString());
        final List<ScannedMediaCandidate.ExternalSubtitleCandidate> results = new ArrayList<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(parent)) {
            for (final Path entry : stream) {
                if (!Files.isRegularFile(entry) || !filenameParser.isSupportedSubtitleFile(entry)) {
                    continue;
                }
                final Optional<String> language = filenameParser.extractSubtitleLanguage(videoBaseName, entry);
                if (language.isPresent()) {
                    final String ext = MediaFilenameParser.extractExtension(entry.getFileName().toString()).orElse("srt");
                    final String codec = "vtt".equals(ext) ? "webvtt" : "subrip";
                    final String langCode = language.get();
                    final String label = "und".equals(langCode)
                            ? "External (" + ext.toUpperCase(Locale.ROOT) + ")"
                            : langCode.toUpperCase(Locale.ROOT) + " (" + ext.toUpperCase(Locale.ROOT) + ")";
                    results.add(new ScannedMediaCandidate.ExternalSubtitleCandidate(langCode, label, codec, entry));
                }
            }
        } catch (final IOException ex) {
            log.debug("Could not enumerate sidecar subtitles in dir={}: {}", parent, ex.getMessage());
        }
        return List.copyOf(results);
    }

    public static boolean isPathWithinRoot(final Path root, final Path target) {
        return target.toAbsolutePath().normalize().startsWith(root.toAbsolutePath().normalize());
    }
}
