ALTER TABLE activity
    MODIFY COLUMN group_id BIGINT NULL COMMENT '활동 그룹 ID',
    ADD COLUMN visible BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN seminar_starts_at DATETIME(6) NULL,
    ADD COLUMN seminar_ends_at DATETIME(6) NULL,
    ADD COLUMN seminar_venue VARCHAR(255) NULL,
    ADD COLUMN first_prize BIGINT NULL;

CREATE TABLE activity_additional_audience (
    activity_id BIGINT NOT NULL,
    audience VARCHAR(50) NOT NULL,
    PRIMARY KEY (activity_id, audience)
);

CREATE TABLE activity_additional_location (
    activity_id BIGINT NOT NULL,
    location VARCHAR(50) NOT NULL,
    PRIMARY KEY (activity_id, location)
);

CREATE TABLE activity_additional_domain (
    activity_id BIGINT NOT NULL,
    domain VARCHAR(50) NOT NULL,
    PRIMARY KEY (activity_id, domain)
);
