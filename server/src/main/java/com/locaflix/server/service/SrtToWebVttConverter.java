package com.locaflix.server.service;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SrtToWebVttConverter {

    private static final String UTF8_BOM = "\uFEFF";
    private static final Pattern SRT_TIMESTAMP_LINE = Pattern.compile(
            "^(\\d{1,2}:\\d{2}:\\d{2})[,.](\\d{3})\\s*-->\\s*(\\d{1,2}:\\d{2}:\\d{2})[,.](\\d{3})(.*)$");
    private static final Pattern DIGITS_ONLY = Pattern.compile("^\\d+$");

    public String convert(final String rawContent) {
        if (rawContent == null || rawContent.isBlank()) {
            return "WEBVTT\n\n";
        }

        String normalized = rawContent;
        if (normalized.startsWith(UTF8_BOM)) {
            normalized = normalized.substring(1);
        }
        normalized = normalized.replace("\r\n", "\n").replace("\r", "\n");

        if (normalized.stripLeading().startsWith("WEBVTT")) {
            return normalized.endsWith("\n") ? normalized : normalized + "\n";
        }

        final String[] lines = normalized.split("\n", -1);
        final StringBuilder vtt = new StringBuilder(normalized.length() + 16);
        vtt.append("WEBVTT\n\n");

        for (int i = 0; i < lines.length; i++) {
            final String line = lines[i];
            final String trimmed = line.trim();

            // Skip numeric SRT cue sequence numbers that immediately precede a timestamp line
            if (DIGITS_ONLY.matcher(trimmed).matches()
                    && i + 1 < lines.length
                    && SRT_TIMESTAMP_LINE.matcher(lines[i + 1].trim()).matches()) {
                continue;
            }

            final Matcher timestampMatcher = SRT_TIMESTAMP_LINE.matcher(trimmed);
            if (timestampMatcher.matches()) {
                final String startTime = padHours(timestampMatcher.group(1)) + "." + timestampMatcher.group(2);
                final String endTime = padHours(timestampMatcher.group(3)) + "." + timestampMatcher.group(4);
                final String cueSettings = timestampMatcher.group(5);
                vtt.append(startTime).append(" --> ").append(endTime);
                if (cueSettings != null && !cueSettings.isBlank()) {
                    vtt.append(' ').append(cueSettings.trim());
                }
                vtt.append('\n');
            } else {
                vtt.append(line).append('\n');
            }
        }

        return vtt.toString();
    }

    private static String padHours(final String hms) {
        final int firstColon = hms.indexOf(':');
        if (firstColon == 1) {
            return "0" + hms;
        }
        return hms;
    }
}
