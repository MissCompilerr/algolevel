package com.algolevel.content.repository;

import com.algolevel.content.entity.AlgorithmEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlgorithmRepository extends JpaRepository<AlgorithmEntity, UUID> {
    Optional<AlgorithmEntity> findBySlug(String slug);
}
