package com.rbac.analyser.controller;

import com.rbac.analyser.dto.AnalysisRequest;
import com.rbac.analyser.dto.AnalysisResult;
import com.rbac.analyser.parser.PolicyParseException;
import com.rbac.analyser.service.PolicyAnalysisService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/policies")
public class PolicyController {

    private final PolicyAnalysisService service;

    public PolicyController(PolicyAnalysisService service) {
        this.service = service;
    }

    @PostMapping("/analyse")
    public AnalysisResult analyse(@Valid @RequestBody AnalysisRequest request) {
        return service.analyse(request);
    }

    @ExceptionHandler(PolicyParseException.class)
    public ResponseEntity<Map<String, String>> onParseError(PolicyParseException e) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("error", e.getMessage()));
    }
}
