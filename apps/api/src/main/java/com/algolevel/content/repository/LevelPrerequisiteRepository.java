package com.algolevel.content.repository;

import com.algolevel.content.entity.LevelPrerequisiteEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LevelPrerequisiteRepository
        extends JpaRepository<LevelPrerequisiteEntity, LevelPrerequisiteEntity.Id> {
    List<LevelPrerequisiteEntity> findAllByIdLevelIdIn(List<UUID> levelIds);

    void deleteAllByIdLevelId(UUID levelId);
}
