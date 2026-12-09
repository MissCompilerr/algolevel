package com.algolevel.study.repository;

import com.algolevel.study.entity.StudySessionEntity;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StudySessionRepository extends JpaRepository<StudySessionEntity, UUID> {
    Optional<StudySessionEntity> findByParticipantIdAndAlgorithmSlug(
            UUID participantId, String algorithmSlug);

    List<StudySessionEntity> findAllByParticipantId(UUID participantId);

    List<StudySessionEntity> findAllByStatusInAndLastActiveAtBefore(
            List<String> statuses, Instant cutoff);
}
