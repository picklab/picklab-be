ALTER TABLE review
    ADD COLUMN rejection_reason VARCHAR(50) NULL,
    ADD COLUMN rejection_detail VARCHAR(1000) NULL,
    ADD COLUMN revision BIGINT NOT NULL DEFAULT 0;
