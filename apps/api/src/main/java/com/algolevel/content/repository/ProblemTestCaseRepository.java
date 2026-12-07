package com.algolevel.content.repository;

import com.algolevel.content.entity.ProblemTestCaseEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProblemTestCaseRepository extends JpaRepository<ProblemTestCaseEntity, UUID> {
    List<ProblemTestCaseEntity> findAllByPracticeProblemIdAndHiddenFalseOrderBySortOrderAsc(
            UUID practiceProblemId);

    List<ProblemTestCaseEntity> findAllByPracticeProblemIdOrderBySortOrderAsc(
            UUID practiceProblemId);
}
