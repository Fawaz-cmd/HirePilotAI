-- HirePilot AI production schema for MariaDB 11.8.
-- Select the target database before running this script.
-- CREATE TABLE IF NOT EXISTS preserves existing tables and data; it does not
-- upgrade a pre-existing table whose definition differs from this schema.

CREATE TABLE IF NOT EXISTS users (
    id BIGINT NOT NULL AUTO_INCREMENT,
    full_name VARCHAR(255) NOT NULL,
    email VARCHAR(255) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    target_role VARCHAR(255) NULL,
    experience_level VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_users PRIMARY KEY (id),
    CONSTRAINT uk_users_email UNIQUE (email)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS resumes (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    stored_filename VARCHAR(255) NOT NULL,
    file_path VARCHAR(255) NOT NULL,
    file_type VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    upload_timestamp DATETIME NOT NULL,
    processing_status VARCHAR(255) NOT NULL,
    CONSTRAINT pk_resumes PRIMARY KEY (id),
    INDEX idx_resumes_user_uploaded (user_id, upload_timestamp),
    CONSTRAINT fk_resumes_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS resume_analysis (
    id BIGINT NOT NULL AUTO_INCREMENT,
    resume_id BIGINT NOT NULL,
    candidate_name VARCHAR(255) NULL,
    professional_summary TEXT NULL,
    experience_level VARCHAR(255) NULL,
    resume_score INT NULL,
    education JSON NULL,
    technical_skills JSON NULL,
    projects JSON NULL,
    certifications JSON NULL,
    strengths JSON NULL,
    skill_gaps JSON NULL,
    recommended_roles JSON NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    CONSTRAINT pk_resume_analysis PRIMARY KEY (id),
    CONSTRAINT uk_resume_analysis_resume_id UNIQUE (resume_id),
    CONSTRAINT fk_resume_analysis_resume
        FOREIGN KEY (resume_id) REFERENCES resumes (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL,
    CONSTRAINT pk_password_reset_tokens PRIMARY KEY (id),
    CONSTRAINT uk_password_reset_token_hash UNIQUE (token_hash),
    INDEX idx_password_reset_user_id (user_id),
    INDEX idx_password_reset_expires_at (expires_at),
    CONSTRAINT fk_password_reset_tokens_user
        FOREIGN KEY (user_id) REFERENCES users (id)
        ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS career_roadmaps (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    target_role VARCHAR(255) NOT NULL,
    roadmap_data JSON NOT NULL,
    generated_at DATETIME NOT NULL,
    completed_evaluation_count INT NOT NULL DEFAULT 0,
    resume_analysis_available BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME NOT NULL,
    CONSTRAINT pk_career_roadmaps PRIMARY KEY (id),
    CONSTRAINT uk_career_roadmaps_user_id UNIQUE (user_id),
    CONSTRAINT fk_career_roadmaps_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS preparation_progress (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    topic_name VARCHAR(255) NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME NOT NULL,
    CONSTRAINT pk_preparation_progress PRIMARY KEY (id),
    CONSTRAINT uk_preparation_progress_user_topic
        UNIQUE (user_id, topic_name),
    CONSTRAINT fk_preparation_progress_user
        FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_sessions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    resume_id BIGINT NOT NULL,
    resume_analysis_id BIGINT NULL,
    resume_analysis_snapshot LONGTEXT NOT NULL,
    target_role VARCHAR(255) NOT NULL,
    difficulty VARCHAR(255) NOT NULL,
    status VARCHAR(255) NOT NULL,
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
    CONSTRAINT pk_interview_sessions PRIMARY KEY (id),
    INDEX idx_interview_sessions_user_id (user_id),
    INDEX idx_interview_sessions_resume_id (resume_id),
    INDEX idx_interview_sessions_status (status),
    CONSTRAINT fk_interview_sessions_user
        FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_interview_sessions_resume
        FOREIGN KEY (resume_id) REFERENCES resumes (id),
    CONSTRAINT fk_interview_sessions_resume_analysis
        FOREIGN KEY (resume_analysis_id) REFERENCES resume_analysis (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_questions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    question_number INT NOT NULL,
    question_text TEXT NOT NULL,
    question_type VARCHAR(255) NOT NULL,
    difficulty VARCHAR(255) NOT NULL,
    parent_question_id BIGINT NULL,
    generation_reason TEXT NULL,
    status VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL,
    CONSTRAINT pk_interview_questions PRIMARY KEY (id),
    CONSTRAINT uk_interview_question_order
        UNIQUE (session_id, question_number),
    CONSTRAINT uk_interview_question_id_session
        UNIQUE (id, session_id),
    INDEX idx_interview_questions_session_id (session_id),
    INDEX idx_interview_questions_parent_id (parent_question_id),
    CONSTRAINT fk_interview_questions_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id),
    CONSTRAINT fk_interview_questions_parent
        FOREIGN KEY (parent_question_id) REFERENCES interview_questions (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_answers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    question_id BIGINT NOT NULL,
    session_id BIGINT NOT NULL,
    answer_text TEXT NOT NULL,
    submitted_at DATETIME NOT NULL,
    response_time_seconds INT NULL,
    attempt_number INT NOT NULL DEFAULT 1,
    CONSTRAINT pk_interview_answers PRIMARY KEY (id),
    CONSTRAINT uk_interview_answer_question UNIQUE (question_id),
    INDEX idx_interview_answers_session_id (session_id),
    CONSTRAINT fk_interview_answers_question
        FOREIGN KEY (question_id) REFERENCES interview_questions (id),
    CONSTRAINT fk_interview_answers_session
        FOREIGN KEY (session_id) REFERENCES interview_sessions (id),
    CONSTRAINT fk_interview_answers_question_session
        FOREIGN KEY (question_id, session_id)
        REFERENCES interview_questions (id, session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS interview_evaluations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    answer_id BIGINT NOT NULL,
    status VARCHAR(255) NOT NULL,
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
    CONSTRAINT pk_interview_evaluations PRIMARY KEY (id),
    CONSTRAINT uk_interview_evaluation_answer UNIQUE (answer_id),
    INDEX idx_interview_evaluations_status (status),
    INDEX idx_interview_evaluations_retry (next_retry_at),
    CONSTRAINT fk_interview_evaluations_answer
        FOREIGN KEY (answer_id) REFERENCES interview_answers (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
