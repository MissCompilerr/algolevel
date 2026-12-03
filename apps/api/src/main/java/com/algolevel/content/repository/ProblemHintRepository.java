package com.algolevel.content.repository;

import com.algolevel.content.entity.ProblemHintEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemHintRepository extends JpaRepository<ProblemHintEntity, UUID> {
    List<ProblemHintEntity> findAllByPracticeProblemIdOrderBySortOrderAsc(UUID practiceProblemId);
}
