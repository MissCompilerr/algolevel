package com.algolevel.common.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class OpenApiExportTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void exportOpenApiSpecification() throws Exception {
        MvcResult result =
                mockMvc.perform(get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                        .andExpect(status().isOk())
                        .andReturn();

        String openApiJson = result.getResponse().getContentAsString();
        assertThat(openApiJson).isNotEmpty();
        assertThat(openApiJson).contains("openapi");
        assertThat(openApiJson).contains("/api/v1/ping");

        // Format JSON with 2-space indentation for clean git diffs
        com.fasterxml.jackson.databind.ObjectMapper mapper =
                new com.fasterxml.jackson.databind.ObjectMapper();
        Object jsonObject = mapper.readValue(openApiJson, Object.class);
        String prettyJson =
                mapper.writerWithDefaultPrettyPrinter().writeValueAsString(jsonObject) + "\n";

        // Format or write directly to target destinations
        Path[] targets =
                new Path[] {
                    Paths.get("../../packages/api-client/openapi.json"),
                    Paths.get("../../docs/schemas/openapi.json")
                };

        for (Path target : targets) {
            Path parent = target.toAbsolutePath().normalize().getParent();
            if (parent != null && !Files.exists(parent)) {
                Files.createDirectories(parent);
            }
            Files.writeString(target.toAbsolutePath().normalize(), prettyJson);
        }
    }
}
