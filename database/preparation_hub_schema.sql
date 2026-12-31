CREATE TABLE IF NOT EXISTS preparation_progress (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    topic_name VARCHAR(255) NOT NULL,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at DATETIME NOT NULL,

    CONSTRAINT uk_preparation_progress_user_topic
        UNIQUE (user_id, topic_name),
    CONSTRAINT fk_preparation_progress_user
        FOREIGN KEY (user_id) REFERENCES users (id)
);
