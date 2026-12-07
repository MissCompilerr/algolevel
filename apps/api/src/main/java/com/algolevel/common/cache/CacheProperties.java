package com.algolevel.common.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.cache")
public class CacheProperties {

    private String keyPrefix = "dev:";
    private long worldsTtlMinutes = 30;
    private long levelsTtlMinutes = 30;
    private long algorithmTtlMinutes = 30;
    private long practiceTtlMinutes = 15;
    private int circuitFailureThreshold = 3;
    private long circuitOpenSeconds = 15;
    private boolean edgeHeadersEnabled = false;
    private long edgeSMaxAgeSeconds = 300;
    private long edgeStaleWhileRevalidateSeconds = 60;

    public String getKeyPrefix() {
        return keyPrefix;
    }

    public void setKeyPrefix(String keyPrefix) {
        this.keyPrefix = keyPrefix;
    }

    public long getWorldsTtlMinutes() {
        return worldsTtlMinutes;
    }

    public void setWorldsTtlMinutes(long worldsTtlMinutes) {
        this.worldsTtlMinutes = worldsTtlMinutes;
    }

    public long getLevelsTtlMinutes() {
        return levelsTtlMinutes;
    }

    public void setLevelsTtlMinutes(long levelsTtlMinutes) {
        this.levelsTtlMinutes = levelsTtlMinutes;
    }

    public long getAlgorithmTtlMinutes() {
        return algorithmTtlMinutes;
    }

    public void setAlgorithmTtlMinutes(long algorithmTtlMinutes) {
        this.algorithmTtlMinutes = algorithmTtlMinutes;
    }

    public long getPracticeTtlMinutes() {
        return practiceTtlMinutes;
    }

    public void setPracticeTtlMinutes(long practiceTtlMinutes) {
        this.practiceTtlMinutes = practiceTtlMinutes;
    }

    public int getCircuitFailureThreshold() {
        return circuitFailureThreshold;
    }

    public void setCircuitFailureThreshold(int circuitFailureThreshold) {
        this.circuitFailureThreshold = circuitFailureThreshold;
    }

    public long getCircuitOpenSeconds() {
        return circuitOpenSeconds;
    }

    public void setCircuitOpenSeconds(long circuitOpenSeconds) {
        this.circuitOpenSeconds = circuitOpenSeconds;
    }

    public boolean isEdgeHeadersEnabled() {
        return edgeHeadersEnabled;
    }

    public void setEdgeHeadersEnabled(boolean edgeHeadersEnabled) {
        this.edgeHeadersEnabled = edgeHeadersEnabled;
    }

    public long getEdgeSMaxAgeSeconds() {
        return edgeSMaxAgeSeconds;
    }

    public void setEdgeSMaxAgeSeconds(long edgeSMaxAgeSeconds) {
        this.edgeSMaxAgeSeconds = edgeSMaxAgeSeconds;
    }

    public long getEdgeStaleWhileRevalidateSeconds() {
        return edgeStaleWhileRevalidateSeconds;
    }

    public void setEdgeStaleWhileRevalidateSeconds(long edgeStaleWhileRevalidateSeconds) {
        this.edgeStaleWhileRevalidateSeconds = edgeStaleWhileRevalidateSeconds;
    }
}
