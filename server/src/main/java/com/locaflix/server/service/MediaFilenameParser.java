package com.locaflix.server.service;

import com.locaflix.server.domain.MediaType;
import com.locaflix.server.dto.ParsedMediaFilename;
import com.locaflix.server.dto.ParsedMediaFilenameBuilder;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class MediaFilenameParser {

    public static final Set<String> SUPPORTED_VIDEO_EXTENSIONS = Set.of("mp4", "mkv", "webm", "mov", "m4v");
    public static final Set<String> SUPPORTED_SUBTITLE_EXTENSIONS = Set.of("srt", "vtt");

    private static final Pattern EPISODE_SXE_PATTERN = Pattern.compile(
            "^(.*?)[\\s._-]+[Ss](\\d{1,2})[Ee](\\d{1,3})(?:[Ee]\\d{1,3})?(?:[\\s._-]+(.*))?$");
    private static final Pattern EPISODE_X_PATTERN = Pattern.compile(
            "^(.*?)[\\s._-]+(\\d{1,2})[xX](\\d{1,3})(?:[\\s._-]+(.*))?$");
    private static final Pattern MOVIE_PAREN_YEAR_PATTERN = Pattern.compile(
            "^(.*?)[\\s._-]+\\((\\d{4})\\).*$");
    private static final Pattern MOVIE_BARE_YEAR_PATTERN = Pattern.compile(
            "^(.*)[\\s._-]+((?:19|20)\\d{2})(?:[\\s._-]+.*)?$");
    private static final Pattern NOISE_TAGS_PATTERN = Pattern.compile(
            "(?i)\\b(2160p|1080p|720p|480p|4k|uhd|hdr10\\+?|hdr|dv|dolby[ ._-]?vision|bluray|bdrip|web-?dl|webrip|remux|x264|x265|h\\.?264|h\\.?265|hevc|av1|aac|ac3|eac3|dts(?:-hd)?|truehd|atmos|10bit)\\b.*$");
    private static final Pattern BRACKET_CONTENT_PATTERN = Pattern.compile("\\[[^\\]]*]");
    private static final Pattern MULTI_SPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern LANG_CODE_PATTERN = Pattern.compile("^[a-zA-Z]{2,3}(?:-[a-zA-Z]{2})?$");

    public boolean isSupportedVideoFile(final Path path) {
        if (path == null || path.getFileName() == null) {
            return false;
        }
        return extractExtension(path.getFileName().toString())
                .map(SUPPORTED_VIDEO_EXTENSIONS::contains)
                .orElse(false);
    }

    public boolean isSupportedSubtitleFile(final Path path) {
        if (path == null || path.getFileName() == null) {
            return false;
        }
        return extractExtension(path.getFileName().toString())
                .map(SUPPORTED_SUBTITLE_EXTENSIONS::contains)
                .orElse(false);
    }

    public ParsedMediaFilename parse(final Path mediaPath) {
        final String fileName = mediaPath.getFileName().toString();
        final String container = extractExtension(fileName).orElse("mp4");
        final String baseName = stripExtension(fileName);
        final String resolutionHint = detectResolutionHint(baseName);

        final Optional<ParsedMediaFilename> episodeMatch = tryParseEpisode(baseName, container, resolutionHint);
        if (episodeMatch.isPresent()) {
            return episodeMatch.get();
        }
        return parseMovie(baseName, container, resolutionHint);
    }

    public Optional<String> extractSubtitleLanguage(final String videoBaseName, final Path subtitlePath) {
        final String subFileName = subtitlePath.getFileName().toString();
        final String subBase = stripExtension(subFileName);
        if (subBase.equalsIgnoreCase(videoBaseName)) {
            return Optional.of("und");
        }
        final String prefix = videoBaseName + ".";
        if (subBase.length() > prefix.length()
                && subBase.regionMatches(true, 0, prefix, 0, prefix.length())) {
            final String suffix = subBase.substring(prefix.length()).trim();
            final String firstToken = suffix.split("[._\\s]+")[0];
            if (LANG_CODE_PATTERN.matcher(firstToken).matches()) {
                return Optional.of(firstToken.toLowerCase(Locale.ROOT));
            }
            return Optional.of("und");
        }
        return Optional.empty();
    }

    private Optional<ParsedMediaFilename> tryParseEpisode(
            final String baseName,
            final String container,
            final String resolutionHint) {
        Matcher matcher = EPISODE_SXE_PATTERN.matcher(baseName);
        if (!matcher.matches()) {
            matcher = EPISODE_X_PATTERN.matcher(baseName);
            if (!matcher.matches()) {
                return Optional.empty();
            }
        }

        final String rawSeries = matcher.group(1);
        final int seasonNumber = Integer.parseInt(matcher.group(2));
        final int episodeNumber = Integer.parseInt(matcher.group(3));
        final String rawTail = matcher.group(4);

        final String seriesTitle = cleanTitle(rawSeries);
        final String cleanedEpisodeTitle = rawTail == null ? "" : cleanTitle(stripNoise(rawTail));
        final String episodeTitle = cleanedEpisodeTitle.isBlank()
                ? String.format("%s S%02dE%02d", seriesTitle, seasonNumber, episodeNumber)
                : cleanedEpisodeTitle;

        return Optional.of(ParsedMediaFilenameBuilder.builder()
                .mediaType(MediaType.EPISODE)
                .title(episodeTitle)
                .seriesTitle(seriesTitle)
                .releaseYear(null)
                .seasonNumber(seasonNumber)
                .episodeNumber(episodeNumber)
                .containerFormat(container)
                .resolutionHint(resolutionHint)
                .build());
    }

    private ParsedMediaFilename parseMovie(
            final String baseName,
            final String container,
            final String resolutionHint) {
        final Matcher parenMatcher = MOVIE_PAREN_YEAR_PATTERN.matcher(baseName);
        if (parenMatcher.matches()) {
            return ParsedMediaFilenameBuilder.builder()
                    .mediaType(MediaType.MOVIE)
                    .title(cleanTitle(parenMatcher.group(1)))
                    .seriesTitle(null)
                    .releaseYear(Integer.parseInt(parenMatcher.group(2)))
                    .seasonNumber(null)
                    .episodeNumber(null)
                    .containerFormat(container)
                    .resolutionHint(resolutionHint)
                    .build();
        }

        final Matcher bareMatcher = MOVIE_BARE_YEAR_PATTERN.matcher(baseName);
        if (bareMatcher.matches()) {
            final String candidateTitle = cleanTitle(bareMatcher.group(1));
            if (!candidateTitle.isBlank()) {
                return ParsedMediaFilenameBuilder.builder()
                        .mediaType(MediaType.MOVIE)
                        .title(candidateTitle)
                        .seriesTitle(null)
                        .releaseYear(Integer.parseInt(bareMatcher.group(2)))
                        .seasonNumber(null)
                        .episodeNumber(null)
                        .containerFormat(container)
                        .resolutionHint(resolutionHint)
                        .build();
            }
        }

        return ParsedMediaFilenameBuilder.builder()
                .mediaType(MediaType.MOVIE)
                .title(cleanTitle(stripNoise(baseName)))
                .seriesTitle(null)
                .releaseYear(null)
                .seasonNumber(null)
                .episodeNumber(null)
                .containerFormat(container)
                .resolutionHint(resolutionHint)
                .build();
    }

    private static String stripNoise(final String raw) {
        final String withoutBrackets = BRACKET_CONTENT_PATTERN.matcher(raw).replaceAll(" ");
        return NOISE_TAGS_PATTERN.matcher(withoutBrackets).replaceAll(" ");
    }

    private static String cleanTitle(final String raw) {
        final String normalized = BRACKET_CONTENT_PATTERN.matcher(raw)
                .replaceAll(" ")
                .replace('.', ' ')
                .replace('_', ' ')
                .replaceAll("[-\\s]+$", "")
                .replaceAll("^[-\\s]+", "");
        return MULTI_SPACE_PATTERN.matcher(normalized).replaceAll(" ").trim();
    }

    private static String detectResolutionHint(final String baseName) {
        final String lower = baseName.toLowerCase(Locale.ROOT);
        if (lower.contains("2160p") || lower.contains("4k") || lower.contains("uhd")) {
            return "4K Ultra HD";
        }
        if (lower.contains("1080p")) {
            return "1080p";
        }
        if (lower.contains("720p")) {
            return "720p";
        }
        return null;
    }

    public static Optional<String> extractExtension(final String fileName) {
        final int lastDot = fileName.lastIndexOf('.');
        if (lastDot < 0 || lastDot == fileName.length() - 1) {
            return Optional.empty();
        }
        return Optional.of(fileName.substring(lastDot + 1).toLowerCase(Locale.ROOT));
    }

    public static String stripExtension(final String fileName) {
        final int lastDot = fileName.lastIndexOf('.');
        return lastDot > 0 ? fileName.substring(0, lastDot) : fileName;
    }
}
