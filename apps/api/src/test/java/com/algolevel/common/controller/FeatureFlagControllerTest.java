package com.algolevel.common.controller;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.algolevel.common.config.FeatureFlagProperties;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FeatureFlagController.class)
class FeatureFlagControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockBean private FeatureFlagProperties featureFlagProperties;

    @Test
    @WithMockUser
    @DisplayName("GET /api/v1/features returns 200 with active feature flags")
    void getFeaturesReturnsOk() throws Exception {
        given(featureFlagProperties.getFeatures())
                .willReturn(
                        Map.of(
                                "python-trace-visualizer",
                                true,
                                "quiz-mode",
                                false,
                                "judging.enabled",
                                false));

        mockMvc.perform(get("/api/v1/features"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.python-trace-visualizer").value(true))
                .andExpect(jsonPath("$.data.quiz-mode").value(false))
                .andExpect(jsonPath("$.data['judging.enabled']").value(false));
    }
}
