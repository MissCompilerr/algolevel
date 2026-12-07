package com.algolevel.practice.repository;

import com.algolevel.practice.entity.SubmissionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionRepository extends JpaRepository<SubmissionEntity, UUID> {

    List<SubmissionEntity> findAllByUserIdAndProblemIdOrderByCreatedAtDesc(
            UUID userId, UUID problemId);

    List<SubmissionEntity> findAllByAnonymousIdAndProblemIdOrderByCreatedAtDesc(
            String anonymousId, UUID problemId);

    Optional<SubmissionEntity> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    Optional<SubmissionEntity> findByAnonymousIdAndIdempotencyKey(
            String anonymousId, String idempotencyKey);
}
