package com.algolevel.execution.client;

import com.algolevel.common.exception.DomainException;
import com.algolevel.execution.config.PistonProperties;
import com.algolevel.execution.dto.PistonExecuteRequest;
import com.algolevel.execution.dto.PistonExecuteResponse;
import com.algolevel.execution.dto.PistonRuntime;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

@Component
public class HttpPistonClient implements PistonClient {

    private static final Logger log = LoggerFactory.getLogger(HttpPistonClient.class);

    private final RestClient restClient;
    private final PistonProperties properties;

    @org.springframework.beans.factory.annotation.Autowired
    public HttpPistonClient(PistonProperties properties, RestClient.Builder builder) {
        this.properties = properties;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMs()));

        this.restClient =
                builder.baseUrl(properties.getBaseUrl()).requestFactory(requestFactory).build();
    }

    /** Package-private constructor for testing with custom RestClient. */
    HttpPistonClient(RestClient restClient, PistonProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    @Override
    public PistonExecuteResponse execute(PistonExecuteRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Execution request must not be null");
        }

        log.debug(
                "Dispatching execution to Piston: lang={}, version={}",
                request.language(),
                request.version());

        try {
            return restClient
                    .post()
                    .uri("/api/v2/execute")
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(PistonExecuteResponse.class);
        } catch (ResourceAccessException ex) {
            log.error(
                    "Failed to connect to Piston execution engine at {}: {}",
                    properties.getBaseUrl(),
                    ex.getMessage());
            throw new DomainException(
                    "Execution service is temporarily unavailable",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "PISTON_UNREACHABLE");
        } catch (Exception ex) {
            log.error("Error communicating with Piston execution engine", ex);
            throw new DomainException(
                    "Failed to execute code in sandbox environment",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "EXECUTION_FAILED");
        }
    }

    @Override
    public List<PistonRuntime> getRuntimes() {
        log.debug("Fetching available runtimes from Piston");
        try {
            List<PistonRuntime> runtimes =
                    restClient
                            .get()
                            .uri("/api/v2/runtimes")
                            .accept(MediaType.APPLICATION_JSON)
                            .retrieve()
                            .body(new ParameterizedTypeReference<List<PistonRuntime>>() {});
            return runtimes != null ? runtimes : List.of();
        } catch (ResourceAccessException ex) {
            log.error(
                    "Failed to fetch runtimes from Piston at {}: {}",
                    properties.getBaseUrl(),
                    ex.getMessage());
            throw new DomainException(
                    "Execution service runtimes are temporarily unavailable",
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "PISTON_UNREACHABLE");
        } catch (Exception ex) {
            log.error("Error fetching runtimes from Piston", ex);
            throw new DomainException(
                    "Failed to query available execution runtimes",
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "EXECUTION_RUNTIMES_FAILED");
        }
    }
}
