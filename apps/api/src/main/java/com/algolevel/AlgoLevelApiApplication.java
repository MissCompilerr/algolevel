package com.algolevel;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(com.algolevel.common.config.FeatureFlagProperties.class)
public class AlgoLevelApiApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlgoLevelApiApplication.class, args);
    }
}

