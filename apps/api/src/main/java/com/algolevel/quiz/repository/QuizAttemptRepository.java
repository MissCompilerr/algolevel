package com.algolevel.quiz.repository;

import com.algolevel.quiz.entity.QuizAttemptEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptRepository extends JpaRepository<QuizAttemptEntity, UUID> {

    Optional<QuizAttemptEntity> findByUserIdAndAlgorithmIdAndStatus(
            UUID userId, UUID algorithmId, String status);

    Optional<QuizAttemptEntity> findByAnonymousIdAndAlgorithmIdAndStatus(
            String anonymousId, UUID algorithmId, String status);

    Optional<QuizAttemptEntity> findTopByUserIdAndAlgorithmIdOrderByStartedAtDesc(
            UUID userId, UUID algorithmId);

    Optional<QuizAttemptEntity> findTopByAnonymousIdAndAlgorithmIdOrderByStartedAtDesc(
            String anonymousId, UUID algorithmId);

    List<QuizAttemptEntity> findAllByAnonymousId(String anonymousId);
}
