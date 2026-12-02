package com.algolevel.content.repository;

import com.algolevel.content.entity.PracticeProblemEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PracticeProblemRepository extends JpaRepository<PracticeProblemEntity, UUID> {
    List<PracticeProblemEntity> findAllByAlgorithmVersionIdOrderBySortOrderAsc(
            UUID algorithmVersionId);
}
