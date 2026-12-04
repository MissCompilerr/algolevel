package com.algolevel.quiz.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "algolevel.quiz")
public class QuizScoringProperties {

    private int oneStarMinScore = 70;
    private int twoStarMinScore = 85;
    private int threeStarMinScore = 100;
    private int attemptTtlMinutes = 20;
    private int retryCooldownSeconds = 5;
    private int maxAttemptsPerMinute = 10;

    public int getOneStarMinScore() {
        return oneStarMinScore;
    }

    public void setOneStarMinScore(int oneStarMinScore) {
        this.oneStarMinScore = oneStarMinScore;
    }

    public int getTwoStarMinScore() {
        return twoStarMinScore;
    }

    public void setTwoStarMinScore(int twoStarMinScore) {
        this.twoStarMinScore = twoStarMinScore;
    }

    public int getThreeStarMinScore() {
        return threeStarMinScore;
    }

    public void setThreeStarMinScore(int threeStarMinScore) {
        this.threeStarMinScore = threeStarMinScore;
    }

    public int getAttemptTtlMinutes() {
        return attemptTtlMinutes;
    }

    public void setAttemptTtlMinutes(int attemptTtlMinutes) {
        this.attemptTtlMinutes = attemptTtlMinutes;
    }

    public int getRetryCooldownSeconds() {
        return retryCooldownSeconds;
    }

    public void setRetryCooldownSeconds(int retryCooldownSeconds) {
        this.retryCooldownSeconds = retryCooldownSeconds;
    }

    public int getMaxAttemptsPerMinute() {
        return maxAttemptsPerMinute;
    }

    public void setMaxAttemptsPerMinute(int maxAttemptsPerMinute) {
        this.maxAttemptsPerMinute = maxAttemptsPerMinute;
    }
}
