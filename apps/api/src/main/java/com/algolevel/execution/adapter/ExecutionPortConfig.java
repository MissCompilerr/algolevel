package com.algolevel.execution.adapter;

import com.algolevel.common.config.FeatureFlagProperties;
import com.algolevel.execution.client.PistonClient;
import com.algolevel.execution.port.ExecutionPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ExecutionPortConfig {

    @Bean
    public ExecutionPort executionPort(
            FeatureFlagProperties featureFlags, PistonClient pistonClient) {
        if (featureFlags.isEnabled("judging.enabled")) {
            return new PistonAdapter(pistonClient);
        }
        return new NoopAdapter();
    }
}
