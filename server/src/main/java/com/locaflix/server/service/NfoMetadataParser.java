package com.locaflix.server.service;

import com.locaflix.server.dto.NfoMetadata;
import com.locaflix.server.dto.NfoMetadataBuilder;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

@Slf4j
@Component
public class NfoMetadataParser {

    public Optional<NfoMetadata> parse(final Path nfoPath) {
        if (nfoPath == null || !Files.isRegularFile(nfoPath)) {
            return Optional.empty();
        }
        try (InputStream inputStream = Files.newInputStream(nfoPath)) {
            final DocumentBuilderFactory factory = createSecureDocumentBuilderFactory();
            final Document document = factory.newDocumentBuilder().parse(inputStream);
            final Element root = document.getDocumentElement();
            if (root == null) {
                return Optional.empty();
            }

            final String title = readFirstTagText(root, "title");
            final String overview = firstNonBlank(readFirstTagText(root, "plot"), readFirstTagText(root, "outline"));
            final Integer year = parseYear(readFirstTagText(root, "year"), readFirstTagText(root, "premiered"));
            final String ageRating = firstNonBlank(readFirstTagText(root, "mpaa"), readFirstTagText(root, "certification"));
            final List<String> genres = readAllTagTexts(root, "genre");
            final Integer seasonNumber = parseInteger(readFirstTagText(root, "season"));
            final Integer episodeNumber = parseInteger(readFirstTagText(root, "episode"));

            return Optional.of(NfoMetadataBuilder.builder()
                    .title(title)
                    .overview(overview)
                    .releaseYear(year)
                    .ageRating(ageRating)
                    .genres(genres)
                    .seasonNumber(seasonNumber)
                    .episodeNumber(episodeNumber)
                    .build());
        } catch (final ParserConfigurationException | SAXException | IOException ex) {
            log.warn("Failed to parse NFO file path={}: {}", nfoPath, ex.getMessage());
            return Optional.empty();
        }
    }

    private static DocumentBuilderFactory createSecureDocumentBuilderFactory() throws ParserConfigurationException {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        return factory;
    }

    private static String readFirstTagText(final Element root, final String tagName) {
        final NodeList nodes = root.getElementsByTagName(tagName);
        if (nodes.getLength() == 0) {
            return null;
        }
        final String text = nodes.item(0).getTextContent();
        return (text == null || text.isBlank()) ? null : text.trim();
    }

    private static List<String> readAllTagTexts(final Element root, final String tagName) {
        final NodeList nodes = root.getElementsByTagName(tagName);
        final List<String> results = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            final String text = nodes.item(i).getTextContent();
            if (text != null && !text.isBlank()) {
                results.add(text.trim());
            }
        }
        return List.copyOf(results);
    }

    private static Integer parseYear(final String yearTag, final String premieredTag) {
        final Integer directYear = parseInteger(yearTag);
        if (directYear != null) {
            return directYear;
        }
        if (premieredTag != null && premieredTag.length() >= 4) {
            return parseInteger(premieredTag.substring(0, 4));
        }
        return null;
    }

    private static Integer parseInteger(final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (final NumberFormatException _) {
            return null;
        }
    }

    private static String firstNonBlank(final String first, final String second) {
        return (first != null && !first.isBlank()) ? first : second;
    }
}
