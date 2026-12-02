package com.algolevel.content.repository;

import com.algolevel.content.entity.AlgorithmVersionEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlgorithmVersionRepository extends JpaRepository<AlgorithmVersionEntity, UUID> {
    Optional<AlgorithmVersionEntity> findByAlgorithmIdAndStatus(UUID algorithmId, String status);

    Optional<AlgorithmVersionEntity> findTopByAlgorithmIdOrderByVersionNumberDesc(UUID algorithmId);

    List<AlgorithmVersionEntity> findAllByOrderByCreatedAtDesc();
}
