package com.hirepilot.backend.interview.repository;

import com.hirepilot.backend.interview.entity.InterviewSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface InterviewSessionRepository
        extends JpaRepository<InterviewSession, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select session from InterviewSession session where session.id = :id")
    Optional<InterviewSession> findByIdForUpdate(@Param("id") Long id);

    List<InterviewSession> findAllByUserId(Long userId);
}
