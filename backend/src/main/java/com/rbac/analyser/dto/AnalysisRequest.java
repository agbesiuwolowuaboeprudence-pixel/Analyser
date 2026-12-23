package com.rbac.analyser.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record AnalysisRequest(
        @NotNull PolicyFormat format,
        @NotBlank String content) {
}
