package com.locaflix.server.service;

import com.locaflix.server.config.LocaflixMediaProperties;
import com.locaflix.server.config.LocaflixTranscodeProperties;
import com.locaflix.server.domain.MediaItem;
import com.locaflix.server.dto.BinaryMediaResource;
import com.locaflix.server.dto.SubprocessResult;
import com.locaflix.server.exception.ResourceNotFoundException;
import com.locaflix.server.exception.TranscodeException;
import com.locaflix.server.repository.MediaItemRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class StoryboardService {

    private static final Duration SPRITE_GENERATION_TIMEOUT = Duration.ofSeconds(60);

    private final MediaItemRepository mediaItemRepository;
    private final StoryboardVttGenerator vttGenerator;
    private final StructuredSubprocessRunner subprocessRunner;
    private final LocaflixMediaProperties mediaProperties;
    private final LocaflixTranscodeProperties transcodeProperties;

    public String generateStoryboardVtt(final Long mediaId, final String streamToken) {
        final MediaItem item = loadMediaItem(mediaId);
        return vttGenerator.generateVtt(item.getDurationSeconds(), streamToken);
    }

    public BinaryMediaResource loadOrGenerateSpriteSheet(final Long mediaId) {
        final MediaItem item = loadMediaItem(mediaId);
        final Path spriteFile = resolveSpriteFile(mediaId);

        if (!isNonEmptyFile(spriteFile)) {
            generateSpriteSheetOnDisk(item, spriteFile);
        }

        try {
            final long size = Files.size(spriteFile);
            return new BinaryMediaResource(new FileSystemResource(spriteFile), MediaType.IMAGE_JPEG, size);
        } catch (final IOException ex) {
            throw new TranscodeException("Storyboard sprite file unreadable for mediaId=" + mediaId, ex);
        }
    }

    private void generateSpriteSheetOnDisk(final MediaItem item, final Path spriteFile) {
        final Path mediaFile = Path.of(item.getFilePath()).toAbsolutePath().normalize();
        if (!Files.isRegularFile(mediaFile)) {
            throw new ResourceNotFoundException("Media source file not found for storyboard generation: mediaId=" + item.getId());
        }

        try {
            Files.createDirectories(spriteFile.getParent());
        } catch (final IOException ex) {
            throw new TranscodeException("Unable to create storyboard cache directory", ex);
        }

        final StoryboardVttGenerator.StoryboardGrid grid = vttGenerator.calculateGrid(item.getDurationSeconds());
        final String filterGraph = String.format(
                "fps=1/%d,scale=%d:%d:force_original_aspect_ratio=decrease,pad=%d:%d:(ow-iw)/2:(oh-ih)/2,tile=%dx%d",
                grid.intervalSeconds(),
                grid.tileWidth(),
                grid.tileHeight(),
                grid.tileWidth(),
                grid.tileHeight(),
                StoryboardVttGenerator.GRID_COLUMNS,
                grid.rows());

        final List<String> command = List.of(
                transcodeProperties.ffmpegBinary(),
                "-y",
                "-hide_banner",
                "-loglevel", "error",
                "-i", mediaFile.toString(),
                "-vf", filterGraph,
                "-frames:v", "1",
                "-q:v", "4",
                spriteFile.toString());

        log.info("Generating storyboard sprite sheet mediaId={} grid={}x{}",
                item.getId(), StoryboardVttGenerator.GRID_COLUMNS, grid.rows());
        final SubprocessResult result = subprocessRunner.run(command, SPRITE_GENERATION_TIMEOUT);
        if (!result.isSuccess() || !isNonEmptyFile(spriteFile)) {
            throw new TranscodeException("Failed to generate storyboard sprite for mediaId=" + item.getId()
                    + ": " + result.stderr().trim());
        }
    }

    private MediaItem loadMediaItem(final Long mediaId) {
        return mediaItemRepository.findById(mediaId)
                .orElseThrow(() -> new ResourceNotFoundException("Media item not found: " + mediaId));
    }

    private Path resolveSpriteFile(final Long mediaId) {
        final Path storyboardRoot = Path.of(mediaProperties.scratchDir())
                .toAbsolutePath()
                .normalize()
                .resolve("storyboards")
                .normalize();
        final Path resolved = storyboardRoot.resolve("media-" + mediaId + "-storyboard.jpg").normalize();
        if (!resolved.startsWith(storyboardRoot)) {
            throw new IllegalArgumentException("Invalid storyboard cache path");
        }
        return resolved;
    }

    private static boolean isNonEmptyFile(final Path file) {
        try {
            return Files.isRegularFile(file) && Files.size(file) > 0L;
        } catch (final IOException _) {
            return false;
        }
    }
}
