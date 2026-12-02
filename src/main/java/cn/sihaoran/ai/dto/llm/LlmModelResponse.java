package cn.sihaoran.ai.dto.llm;

import com.fasterxml.jackson.annotation.JsonProperty;

public record LlmModelResponse(
        String id,
        String name,
        String provider,
        String providerLabel,
        @JsonProperty("isDefault") boolean isDefault
) {
}
