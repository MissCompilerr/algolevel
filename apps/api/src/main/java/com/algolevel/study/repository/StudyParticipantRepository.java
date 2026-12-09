package com.algolevel.study.repository;

import com.algolevel.study.entity.StudyParticipantEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudyParticipantRepository extends JpaRepository<StudyParticipantEntity, UUID> {
    List<StudyParticipantEntity> findAllByPreQuizScoreIsNotNull();
}
