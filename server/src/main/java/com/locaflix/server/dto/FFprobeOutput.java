package com.locaflix.server.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record FFprobeOutput(
        List<FFprobeStream> streams,
        FFprobeFormat format
) {
    public FFprobeOutput {
        streams = streams == null ? List.of() : List.copyOf(streams);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FFprobeStream(
            int index,
            @JsonProperty("codec_name") String codecName,
            @JsonProperty("codec_type") String codecType,
            String profile,
            Integer width,
            Integer height,
            Integer channels,
            @JsonProperty("color_transfer") String colorTransfer,
            @JsonProperty("color_primaries") String colorPrimaries,
            Map<String, String> tags,
            @JsonProperty("side_data_list") List<FFprobeSideData> sideDataList
    ) {
        public FFprobeStream {
            tags = tags == null ? Map.of() : Map.copyOf(tags);
            sideDataList = sideDataList == null ? List.of() : List.copyOf(sideDataList);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FFprobeSideData(
            @JsonProperty("side_data_type") String sideDataType
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FFprobeFormat(
            @JsonProperty("format_name") String formatName,
            String duration,
            @JsonProperty("bit_rate") String bitRate,
            String size
    ) {}
}
