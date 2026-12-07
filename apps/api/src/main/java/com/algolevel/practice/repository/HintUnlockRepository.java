package com.algolevel.practice.repository;

import com.algolevel.practice.entity.HintUnlockEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HintUnlockRepository extends JpaRepository<HintUnlockEntity, UUID> {

    List<HintUnlockEntity> findAllByUserIdAndProblemIdOrderByHintLevelAsc(
            UUID userId, UUID problemId);

    List<HintUnlockEntity> findAllByAnonymousIdAndProblemIdOrderByHintLevelAsc(
            String anonymousId, UUID problemId);

    Optional<HintUnlockEntity> findByUserIdAndProblemIdAndHintLevel(
            UUID userId, UUID problemId, int hintLevel);

    Optional<HintUnlockEntity> findByAnonymousIdAndProblemIdAndHintLevel(
            String anonymousId, UUID problemId, int hintLevel);
}
