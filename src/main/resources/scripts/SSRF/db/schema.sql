DROP TABLE IF EXISTS blind_ssrf_webhooks;

-- Webhook URL saved for each Blind SSRF level, mapped to the session that saved it so that
-- users of a shared instance are kept apart.
CREATE TABLE blind_ssrf_webhooks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id VARCHAR(100) NOT NULL,
    level VARCHAR(50) NOT NULL,
    url VARCHAR(2048) NOT NULL,
    CONSTRAINT UK_BLIND_SSRF_WEBHOOKS_SESSION_LEVEL UNIQUE (session_id, level)
);

GRANT ALL ON blind_ssrf_webhooks TO application;
