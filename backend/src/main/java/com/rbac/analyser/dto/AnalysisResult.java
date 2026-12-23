package com.rbac.analyser.dto;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public record AnalysisResult(List<Finding> findings, Map<Severity, Long> summary) {

    public static AnalysisResult of(List<Finding> findings) {
        Map<Severity, Long> summary = new EnumMap<>(Severity.class);
        for (Severity s : Severity.values()) {
            summary.put(s, 0L);
        }
        findings.forEach(f -> summary.merge(f.severity(), 1L, Long::sum));
        return new AnalysisResult(findings, summary);
    }
}
