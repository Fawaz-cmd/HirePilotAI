package com.hirepilot.backend.preparation.repository;

import com.hirepilot.backend.preparation.entity.PreparationProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PreparationProgressRepository
        extends JpaRepository<PreparationProgress, Long> {

    List<PreparationProgress> findByUserId(Long userId);

    Optional<PreparationProgress> findByUserIdAndTopicName(
            Long userId,
            String topicName
    );
}
