package com.locaflix.server.service;

import com.locaflix.server.dto.EnrichedMetadata;
import com.locaflix.server.dto.ParsedMediaFilename;
import java.util.Optional;

public interface MetadataEnricher {

    boolean isEnabled();

    Optional<EnrichedMetadata> enrich(final ParsedMediaFilename parsedFilename);
}
