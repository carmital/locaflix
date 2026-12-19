package com.locaflix.server.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.locaflix.server.dto.NfoMetadata;
import com.locaflix.server.service.NfoMetadataParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NfoMetadataParserTest {

    private final NfoMetadataParser parser = new NfoMetadataParser();

    @TempDir
    Path tempDir;

    @Test
    void shouldParseMovieNfoMetadata_whenValidPlexKodiXmlProvided() throws Exception {
        // Given
        final Path nfoFile = tempDir.resolve("Inception (2010).nfo");
        Files.writeString(nfoFile, """
                <?xml version="1.0" encoding="UTF-8"?>
                <movie>
                    <title>Inception</title>
                    <plot>A thief enters dreams to plant an idea.</plot>
                    <year>2010</year>
                    <mpaa>PG-13</mpaa>
                    <genre>Sci-Fi</genre>
                    <genre>Action</genre>
                </movie>
                """);

        // When
        final Optional<NfoMetadata> result = parser.parse(nfoFile);

        // Then
        assertThat(result).isPresent();
        assertThat(result.get().title()).isEqualTo("Inception");
        assertThat(result.get().overview()).isEqualTo("A thief enters dreams to plant an idea.");
        assertThat(result.get().releaseYear()).isEqualTo(2010);
        assertThat(result.get().ageRating()).isEqualTo("PG-13");
        assertThat(result.get().genres()).containsExactly("Sci-Fi", "Action");
    }

    @Test
    void shouldRejectDoctypeXxePayload_whenMaliciousNfoEncountered() throws Exception {
        // Given
        final Path maliciousNfo = tempDir.resolve("xxe.nfo");
        Files.writeString(maliciousNfo, """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE movie [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <movie><title>&xxe;</title></movie>
                """);

        // When
        final Optional<NfoMetadata> result = parser.parse(maliciousNfo);

        // Then
        assertThat(result).isEmpty();
    }
}
