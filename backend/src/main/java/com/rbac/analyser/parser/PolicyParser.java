package com.rbac.analyser.parser;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.rbac.analyser.domain.model.Policy;
import com.rbac.analyser.dto.PolicyFormat;
import org.springframework.stereotype.Component;

/** Turns a JSON or YAML document into the domain {@link Policy}. */
@Component
public class PolicyParser {

    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final ObjectMapper yaml = new ObjectMapper(new YAMLFactory())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    public Policy parse(String content, PolicyFormat format) {
        ObjectMapper mapper = format == PolicyFormat.YAML ? yaml : json;
        try {
            return mapper.readValue(content, Policy.class);
        } catch (JsonProcessingException e) {
            throw new PolicyParseException("Invalid " + format + " policy: " + e.getOriginalMessage(), e);
        }
    }
}
