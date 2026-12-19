package com.locaflix.server.service;

import com.locaflix.server.dto.MediaProbeResult;
import java.nio.file.Path;

public interface MediaProbeGateway {

    MediaProbeResult probe(final Path mediaFile);
}
