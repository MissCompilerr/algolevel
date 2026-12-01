package com.algolevel.execution.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.algolevel.common.exception.DomainException;
import com.algolevel.execution.config.PistonProperties;
import com.algolevel.execution.dto.PistonExecuteRequest;
import com.algolevel.execution.dto.PistonExecuteResponse;
import com.algolevel.execution.dto.PistonRuntime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpPistonClientTest {

    private MockRestServiceServer mockServer;
    private HttpPistonClient pistonClient;
    private PistonProperties properties;

    @BeforeEach
    void setUp() {
        properties = new PistonProperties();
        properties.setBaseUrl("http://localhost:2000");
        properties.setConnectTimeoutMs(1000);
        properties.setReadTimeoutMs(2000);

        RestClient.Builder builder = RestClient.builder().baseUrl(properties.getBaseUrl());
        mockServer = MockRestServiceServer.bindTo(builder).build();
        RestClient restClient = builder.build();

        pistonClient = new HttpPistonClient(restClient, properties);
    }

    @Test
    @DisplayName("should successfully execute python code and map response")
    void executePythonCodeSuccess() {
        String responseJson =
                """
                {
                  "language": "python",
                  "version": "3.10.0",
                  "run": {
                    "stdout": "Hello AlgoLevel\\n",
                    "stderr": "",
                    "output": "Hello AlgoLevel\\n",
                    "code": 0,
                    "signal": null
                  }
                }
                """;

        mockServer
                .expect(requestTo("http://localhost:2000/api/v2/execute"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Content-Type", MediaType.APPLICATION_JSON_VALUE))
                .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

        PistonExecuteRequest request =
                PistonExecuteRequest.of("python", "3.10.0", "print('Hello AlgoLevel')");
        PistonExecuteResponse response = pistonClient.execute(request);

        mockServer.verify();
        assertThat(response).isNotNull();
        assertThat(response.language()).isEqualTo("python");
        assertThat(response.version()).isEqualTo("3.10.0");
        assertThat(response.isSuccess()).isTrue();
        assertThat(response.run().stdout()).isEqualTo("Hello AlgoLevel\n");
        assertThat(response.run().code()).isEqualTo(0);
    }

    @Test
    @DisplayName("should retrieve available runtimes list")
    void getRuntimesSuccess() {
        String runtimesJson =
                """
                [
                  {
                    "language": "python",
                    "version": "3.10.0",
                    "aliases": ["py", "python3"],
                    "runtime": null
                  },
                  {
                    "language": "java",
                    "version": "15.0.2",
                    "aliases": ["java15"],
                    "runtime": "openjdk"
                  }
                ]
                """;

        mockServer
                .expect(requestTo("http://localhost:2000/api/v2/runtimes"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(runtimesJson, MediaType.APPLICATION_JSON));

        List<PistonRuntime> runtimes = pistonClient.getRuntimes();

        mockServer.verify();
        assertThat(runtimes).hasSize(2);
        assertThat(runtimes.get(0).language()).isEqualTo("python");
        assertThat(runtimes.get(1).language()).isEqualTo("java");
    }

    @Test
    @DisplayName("should throw DomainException on server error during execution")
    void executeServerError() {
        mockServer
                .expect(requestTo("http://localhost:2000/api/v2/execute"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError());

        PistonExecuteRequest request = PistonExecuteRequest.of("python", "3.10.0", "exit(1)");

        assertThatThrownBy(() -> pistonClient.execute(request))
                .isInstanceOf(DomainException.class)
                .satisfies(
                        ex -> {
                            DomainException de = (DomainException) ex;
                            assertThat(de.getStatus()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
                            assertThat(de.getErrorCode()).isEqualTo("EXECUTION_FAILED");
                        });

        mockServer.verify();
    }

    @Test
    @DisplayName("should reject null execution request")
    void executeNullRequest() {
        assertThatThrownBy(() -> pistonClient.execute(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
