package com.hirepilot.backend.interview.repository;

import com.hirepilot.backend.interview.entity.InterviewQuestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InterviewQuestionRepository
        extends JpaRepository<InterviewQuestion, Long> {

    Optional<InterviewQuestion> findBySessionIdAndQuestionNumber(
            Long sessionId,
            Integer questionNumber
    );

    List<InterviewQuestion> findAllBySessionIdOrderByQuestionNumberAsc(
            Long sessionId
    );
}
