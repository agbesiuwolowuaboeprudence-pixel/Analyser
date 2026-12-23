package com.rbac.analyser.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PolicyControllerTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private String body(String format, String content) throws Exception {
        return mapper.writeValueAsString(Map.of("format", format, "content", content));
    }

    @Test
    void analysesAPolicyEndToEnd() throws Exception {
        String policy = """
                {
                  "roles": [{"id": "payer"}, {"id": "approver"}],
                  "userRoleAssignments": [
                    {"userId": "bob", "roleId": "payer"},
                    {"userId": "bob", "roleId": "approver"}
                  ],
                  "sodConstraints": [
                    {"id": "sod-1", "mutuallyExclusiveRoles": ["payer", "approver"]}
                  ]
                }
                """;

        mvc.perform(post("/api/policies/analyse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("JSON", policy)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.findings[0].type").value("SOD_VIOLATION"))
                .andExpect(jsonPath("$.findings[0].severity").value("CRITICAL"))
                .andExpect(jsonPath("$.summary.CRITICAL").value(1));
    }

    @Test
    void malformedPolicyReturns400() throws Exception {
        mvc.perform(post("/api/policies/analyse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body("JSON", "{ not json")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void missingContentReturns400() throws Exception {
        mvc.perform(post("/api/policies/analyse")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"format\":\"JSON\"}"))
                .andExpect(status().isBadRequest());
    }
}
