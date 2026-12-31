package com.hirepilot.backend.interview.repository;

import com.hirepilot.backend.interview.entity.InterviewEvaluation;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.Collection;
import java.util.List;

@Repository
public interface InterviewEvaluationRepository
        extends JpaRepository<InterviewEvaluation, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InterviewEvaluation> findByAnswerId(Long answerId);

    List<InterviewEvaluation> findAllByAnswerIdInAndStatus(
            Collection<Long> answerIds,
            String status
    );
}
