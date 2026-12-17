CREATE TABLE users (
    id               UUID         PRIMARY KEY,
    version          BIGINT       NOT NULL DEFAULT 0,
    username         VARCHAR(50)  NOT NULL,
    first_name       VARCHAR(100) NOT NULL,
    last_name        VARCHAR(100) NOT NULL,
    second_last_name VARCHAR(100),
    email            VARCHAR(255) NOT NULL,
    password_hash    VARCHAR(255) NOT NULL,
    role             VARCHAR(32)  NOT NULL,
    remember_token   VARCHAR(255),
    created_on       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_on       TIMESTAMPTZ  NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_users_email    UNIQUE (email),
    CONSTRAINT uk_users_username UNIQUE (username)
);
