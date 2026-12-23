package com.rbac.analyser.service;

import com.rbac.analyser.dto.AnalysisRequest;
import com.rbac.analyser.dto.AnalysisResult;
import com.rbac.analyser.engine.PolicyAnalysisEngine;
import com.rbac.analyser.parser.PolicyParser;
import org.springframework.stereotype.Service;

@Service
public class PolicyAnalysisService {

    private final PolicyParser parser;
    private final PolicyAnalysisEngine engine;

    public PolicyAnalysisService(PolicyParser parser, PolicyAnalysisEngine engine) {
        this.parser = parser;
        this.engine = engine;
    }

    public AnalysisResult analyse(AnalysisRequest request) {
        var policy = parser.parse(request.content(), request.format());
        return AnalysisResult.of(engine.analyse(policy));
    }
}
