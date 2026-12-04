package com.algolevel.progress.repository;

import com.algolevel.progress.entity.UserLevelProgressEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserLevelProgressRepository extends JpaRepository<UserLevelProgressEntity, UUID> {

    List<UserLevelProgressEntity> findAllByUserId(UUID userId);

    List<UserLevelProgressEntity> findAllByAnonymousId(String anonymousId);

    Optional<UserLevelProgressEntity> findByUserIdAndLevelId(UUID userId, UUID levelId);

    Optional<UserLevelProgressEntity> findByAnonymousIdAndLevelId(String anonymousId, UUID levelId);
}
