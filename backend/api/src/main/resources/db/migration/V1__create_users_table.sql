CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE TABLE users (
    id              UUID            DEFAULT uuid_generate_v4() PRIMARY KEY,
    email           VARCHAR(255)    NOT NULL UNIQUE,
    username        VARCHAR(50)     NOT NULL UNIQUE,
    avatar_emoji    VARCHAR(10)     NOT NULL DEFAULT '🌸',
    is_active       BOOLEAN         NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMP       NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMP       NOT NULL DEFAULT NOW()
);
CREATE INDEX idx_users_email ON users(email);
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_users_is_active ON users(is_active);

COMMENT ON TABLE users IS 'All registered My Diary users';
