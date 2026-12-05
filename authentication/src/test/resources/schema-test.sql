CREATE TABLE IF NOT EXISTS users (
                                     user_id CHAR(36) NOT NULL PRIMARY KEY,
                                     firstname VARCHAR(100) NOT NULL,
                                     lastname VARCHAR(100) NOT NULL,
                                     email VARCHAR(254) NOT NULL,
                                     password_hash VARCHAR(255) NOT NULL,
                                     role VARCHAR(30) NOT NULL,

                                     CONSTRAINT uk_users_email UNIQUE (email),
                                     CONSTRAINT ck_users_role CHECK (role IN ('LEARNER', 'SUPPORT'))
);