package com.athilaf.flagplatform.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class FlagControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void evaluateWithoutApiKeyIsRejected() throws Exception {
        mockMvc.perform(get("/api/flags/checkout/evaluate").param("userId", "user-1"))
                .andExpect(status().isForbidden());
    }

    @Test
    void readKeyCanEvaluateButNotCreateFlags() throws Exception {
        mockMvc.perform(get("/api/flags/checkout/evaluate")
                        .header("X-Api-Key", "read-key-123")
                        .param("userId", "user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.flagKey").value("checkout"));

        mockMvc.perform(put("/api/flags/checkout")
                        .header("X-Api-Key", "read-key-123")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new FlagUpsertRequest(true, 100, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminKeyCanCreateAFlagAndEvaluationReflectsIt() throws Exception {
        mockMvc.perform(put("/api/flags/new-dashboard")
                        .header("X-Api-Key", "admin-key-456")
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(
                                new FlagUpsertRequest(true, 100, null))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/flags/new-dashboard/evaluate")
                        .header("X-Api-Key", "read-key-123")
                        .param("userId", "user-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true));
    }

    @Test
    void traceIdIsGeneratedAndEchoedBackWhenNotProvided() throws Exception {
        mockMvc.perform(get("/api/flags/checkout/evaluate")
                        .header("X-Api-Key", "read-key-123")
                        .param("userId", "user-1"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"));
    }

    @Test
    void traceIdProvidedByCallerIsEchoedBackUnchanged() throws Exception {
        mockMvc.perform(get("/api/flags/checkout/evaluate")
                        .header("X-Api-Key", "read-key-123")
                        .header("X-Trace-Id", "trace-abc-123")
                        .param("userId", "user-1"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Trace-Id", "trace-abc-123"));
    }
}
