ALTER TABLE users MODIFY COLUMN password varchar(255) NULL;

CREATE TABLE user_social_accounts (
    id int NOT NULL AUTO_INCREMENT,
    userId int NOT NULL,
    provider varchar(20) NOT NULL,
    providerUserId varchar(255) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    createdAt datetime(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    deletedAt datetime(6) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_social_identity (provider, providerUserId),
    UNIQUE KEY uk_user_social_provider (userId, provider),
    CONSTRAINT fk_social_account_user FOREIGN KEY (userId) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
