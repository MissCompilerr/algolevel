package com.algolevel.common.config;

import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class FeatureFlagProperties {

    private Map<String, Boolean> features = new HashMap<>();

    public Map<String, Boolean> getFeatures() {
        return features;
    }

    public void setFeatures(Map<String, Boolean> features) {
        this.features = features;
    }

    public boolean isEnabled(String key) {
        return Boolean.TRUE.equals(features.get(key));
    }
}
