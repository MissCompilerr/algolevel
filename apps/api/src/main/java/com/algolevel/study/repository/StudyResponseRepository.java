package com.algolevel.study.repository;

import com.algolevel.study.entity.StudyResponseEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyResponseRepository extends JpaRepository<StudyResponseEntity, UUID> {
    boolean existsBySessionId(UUID sessionId);
}
