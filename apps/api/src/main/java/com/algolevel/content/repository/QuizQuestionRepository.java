package com.algolevel.content.repository;

import com.algolevel.content.entity.QuizQuestionEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizQuestionRepository extends JpaRepository<QuizQuestionEntity, UUID> {
    List<QuizQuestionEntity> findAllByAlgorithmVersionIdOrderBySortOrderAsc(
            UUID algorithmVersionId);
}
