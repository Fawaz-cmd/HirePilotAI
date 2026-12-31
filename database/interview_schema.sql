CREATE TABLE IF NOT EXISTS interview_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    resume_id BIGINT NOT NULL,
    resume_analysis_id BIGINT NULL,
    resume_analysis_snapshot LONGTEXT NOT NULL,
    target_role VARCHAR(255) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    status VARCHAR(40) NOT NULL,
    current_question_number INT NOT NULL DEFAULT 1,
    question_generation_attempt_count INT NOT NULL DEFAULT 0,
    question_generation_last_error TEXT NULL,
    question_generation_retry_at DATETIME NULL,
    overall_score DOUBLE NULL,
    strengths JSON NULL,
    weaknesses JSON NULL,
    recommendations JSON NULL,
    started_at DATETIME NOT NULL,
    completed_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,

    CONSTRAINT fk_interview_sessions_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_interview_sessions_resume
        FOREIGN KEY (resume_id) REFERENCES resumes (id),
    CONSTRAINT fk_interview_sessions_resume_analysis
        FOREIGN KEY (resume_analysis_id) REFERENCES resume_analysis (id),
    INDEX idx_interview_sessions_user_id (user_id),
    INDEX idx_interview_sessions_resume_id (resume_id),
    INDEX idx_interview_sessions_status (status)
);

CREATE TABLE IF NOT EXISTS interview_questions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    question_number INT NOT NULL,
    question_text TEXT NOT NULL,
    question_type VARCHAR(30) NOT NULL,
    difficulty VARCHAR(20) NOT NULL,
    parent_question_id BIGINT NULL,
    generation_reason TEXT NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME NOT NULL,

    CONSTRAINT uk_interview_question_order
        UNIQUE (session_id, question_number),
    CONSTRAINT uk_interview_question_id_session
        UNIQUE (id, session_id),
    CONSTRAINT fk_interview_questions_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id),
    CONSTRAINT fk_interview_questions_parent
        FOREIGN KEY (parent_question_id) REFERENCES interview_questions (id),
    INDEX idx_interview_questions_session_id (session_id),
    INDEX idx_interview_questions_parent_id (parent_question_id)
);

CREATE TABLE IF NOT EXISTS interview_answers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    question_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    answer_text TEXT NOT NULL,
    submitted_at DATETIME NOT NULL,
    response_time_seconds INT NULL,
    attempt_number INT NOT NULL DEFAULT 1,

    CONSTRAINT uk_interview_answer_question
        UNIQUE (question_id),
    CONSTRAINT fk_interview_answers_question
        FOREIGN KEY (question_id) REFERENCES interview_questions (id),
    CONSTRAINT fk_interview_answers_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id),
    CONSTRAINT fk_interview_answers_question_session
        FOREIGN KEY (question_id, session_id)
        REFERENCES interview_questions (id, session_id),
    INDEX idx_interview_answers_session_id (session_id)
);

CREATE TABLE IF NOT EXISTS interview_evaluations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    answer_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    score DOUBLE NULL,
    technical_accuracy DOUBLE NULL,
    communication DOUBLE NULL,
    relevance DOUBLE NULL,
    strengths JSON NULL,
    weaknesses JSON NULL,
    feedback TEXT NULL,
    ideal_answer_points JSON NULL,
    follow_up_needed BOOLEAN NULL,
    follow_up_focus VARCHAR(255) NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    last_error TEXT NULL,
    next_retry_at DATETIME NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,

    CONSTRAINT uk_interview_evaluation_answer
        UNIQUE (answer_id),
    CONSTRAINT fk_interview_evaluations_answer
        FOREIGN KEY (answer_id) REFERENCES interview_answers (id),
    INDEX idx_interview_evaluations_status (status),
    INDEX idx_interview_evaluations_retry (next_retry_at)
);

-- Existing installations: run this migration after the tables already exist.
-- The checks make the statements safe to run more than once.
SET @add_question_key = (
    SELECT IF(
        EXISTS (
            SELECT 1
            FROM information_schema.TABLE_CONSTRAINTS
            WHERE CONSTRAINT_SCHEMA = DATABASE()
              AND TABLE_NAME = 'interview_questions'
              AND CONSTRAINT_NAME = 'uk_interview_question_id_session'
        ),
        'SELECT 1',
        'ALTER TABLE interview_questions ADD CONSTRAINT uk_interview_question_id_session UNIQUE (id, session_id)'
    )
);
PREPARE add_question_key FROM @add_question_key;
EXECUTE add_question_key;
DEALLOCATE PREPARE add_question_key;

SET @add_answer_fk = (
    SELECT IF(
        EXISTS (
            SELECT 1
            FROM information_schema.TABLE_CONSTRAINTS
            WHERE CONSTRAINT_SCHEMA = DATABASE()
              AND TABLE_NAME = 'interview_answers'
              AND CONSTRAINT_NAME = 'fk_interview_answers_question_session'
        ),
        'SELECT 1',
        'ALTER TABLE interview_answers ADD CONSTRAINT fk_interview_answers_question_session FOREIGN KEY (question_id, session_id) REFERENCES interview_questions (id, session_id)'
    )
);
PREPARE add_answer_fk FROM @add_answer_fk;
EXECUTE add_answer_fk;
DEALLOCATE PREPARE add_answer_fk;
