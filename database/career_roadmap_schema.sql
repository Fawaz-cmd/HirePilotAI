CREATE TABLE IF NOT EXISTS career_roadmaps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    target_role VARCHAR(255) NOT NULL,
    roadmap_data JSON NOT NULL,
    generated_at DATETIME NOT NULL,
    completed_evaluation_count INT NOT NULL DEFAULT 0,
    resume_analysis_available BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME NOT NULL,

    CONSTRAINT uk_career_roadmaps_user_id UNIQUE (user_id),
    CONSTRAINT fk_career_roadmaps_user
        FOREIGN KEY (user_id) REFERENCES users (id)
);
