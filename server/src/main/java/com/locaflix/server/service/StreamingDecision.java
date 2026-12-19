package com.locaflix.server.service;

import com.locaflix.server.domain.StreamingMode;
import java.util.Objects;

public sealed interface StreamingDecision
        permits StreamingDecision.DirectPlay,
                StreamingDecision.DirectStreamRemux,
                StreamingDecision.HlsTranscode {

    default StreamingMode mode() {
        return switch (this) {
            case DirectPlay _ -> StreamingMode.DIRECT_PLAY;
            case DirectStreamRemux _ -> StreamingMode.DIRECT_STREAM_REMUX;
            case HlsTranscode _ -> StreamingMode.HLS_TRANSCODE;
        };
    }

    record DirectPlay(String mimeType, long chunkSizeBytes) implements StreamingDecision {
        public DirectPlay {
            Objects.requireNonNull(mimeType, "mimeType must not be null");
            if (chunkSizeBytes <= 0) {
                throw new IllegalArgumentException("chunkSizeBytes must be positive");
            }
        }
    }

    record DirectStreamRemux(String reason, String targetAudioCodec, String segmentType) implements StreamingDecision {
        public DirectStreamRemux {
            Objects.requireNonNull(reason, "reason must not be null");
            Objects.requireNonNull(targetAudioCodec, "targetAudioCodec must not be null");
            Objects.requireNonNull(segmentType, "segmentType must not be null");
        }
    }

    record HlsTranscode(
            String reason,
            String targetVideoCodec,
            String targetAudioCodec,
            String hwAccelProfile
    ) implements StreamingDecision {
        public HlsTranscode {
            Objects.requireNonNull(reason, "reason must not be null");
            Objects.requireNonNull(targetVideoCodec, "targetVideoCodec must not be null");
            Objects.requireNonNull(targetAudioCodec, "targetAudioCodec must not be null");
            Objects.requireNonNull(hwAccelProfile, "hwAccelProfile must not be null");
        }
    }
}
