package com.rbac.analyser.dto;

import java.util.List;

public record Finding(
        String type,
        Severity severity,
        String message,
        List<String> subjects,
        String remediation) {
}
