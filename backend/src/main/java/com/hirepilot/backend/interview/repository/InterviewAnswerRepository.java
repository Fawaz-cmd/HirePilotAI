package com.hirepilot.backend.interview.repository;

import com.hirepilot.backend.interview.entity.InterviewAnswer;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.Optional;

@Repository
public interface InterviewAnswerRepository
        extends JpaRepository<InterviewAnswer, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<InterviewAnswer> findByQuestionId(Long questionId);

    List<InterviewAnswer> findAllBySessionIdOrderBySubmittedAtAsc(
            Long sessionId
    );

    List<InterviewAnswer> findAllBySessionIdIn(Collection<Long> sessionIds);
}
