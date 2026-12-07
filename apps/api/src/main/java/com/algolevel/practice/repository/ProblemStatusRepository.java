package com.algolevel.practice.repository;

import com.algolevel.practice.entity.ProblemStatusEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemStatusRepository extends JpaRepository<ProblemStatusEntity, UUID> {

    Optional<ProblemStatusEntity> findByUserIdAndProblemId(UUID userId, UUID problemId);

    Optional<ProblemStatusEntity> findByAnonymousIdAndProblemId(
            String anonymousId, UUID problemId);

    List<ProblemStatusEntity> findAllByUserIdAndProblemIdIn(UUID userId, List<UUID> problemIds);

    List<ProblemStatusEntity> findAllByAnonymousIdAndProblemIdIn(
            String anonymousId, List<UUID> problemIds);

    boolean existsByUserIdAndProblemIdInAndVerificationLevel(
            UUID userId, List<UUID> problemIds, String verificationLevel);

    boolean existsByAnonymousIdAndProblemIdInAndVerificationLevel(
            String anonymousId, List<UUID> problemIds, String verificationLevel);
}
