package com.algolevel.study.repository;

import com.algolevel.study.entity.StudyInviteEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyInviteRepository extends JpaRepository<StudyInviteEntity, UUID> {
    Optional<StudyInviteEntity> findByCodeIgnoreCase(String code);
}
