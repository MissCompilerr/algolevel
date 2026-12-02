package com.algolevel.content.repository;

import com.algolevel.content.entity.WorldEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorldRepository extends JpaRepository<WorldEntity, UUID> {
    List<WorldEntity> findAllByPublishedTrueOrderBySortOrderAsc();

    Optional<WorldEntity> findBySlugAndPublishedTrue(String slug);

    Optional<WorldEntity> findBySlug(String slug);
}
