package com.algolevel.quiz.repository;

import com.algolevel.quiz.entity.MissedQuestionEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MissedQuestionRepository extends JpaRepository<MissedQuestionEntity, UUID> {

    Optional<MissedQuestionEntity> findByUserIdAndQuestionId(UUID userId, UUID questionId);

    Optional<MissedQuestionEntity> findByAnonymousIdAndQuestionId(
            String anonymousId, UUID questionId);
}
