package com.algolevel.quiz.repository;

import com.algolevel.quiz.entity.QuizAttemptAnswerEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface QuizAttemptAnswerRepository extends JpaRepository<QuizAttemptAnswerEntity, UUID> {

    List<QuizAttemptAnswerEntity> findAllByAttemptId(UUID attemptId);
}
