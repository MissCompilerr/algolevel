package com.algolevel.practice.repository;

import com.algolevel.practice.entity.SubmissionTestResultEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SubmissionTestResultRepository
        extends JpaRepository<SubmissionTestResultEntity, UUID> {

    List<SubmissionTestResultEntity> findAllBySubmissionIdOrderByTestIndexAsc(UUID submissionId);
}
