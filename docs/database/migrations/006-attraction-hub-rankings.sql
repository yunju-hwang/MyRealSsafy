CREATE TABLE IF NOT EXISTS attraction_hub_rankings (
    base_ym CHAR(6) NOT NULL,
    area_code CHAR(2) NOT NULL,
    district_code CHAR(5) NOT NULL,
    hub_code VARCHAR(64) NOT NULL,
    hub_name VARCHAR(255) NOT NULL,
    hub_rank SMALLINT UNSIGNED NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    attraction_id BIGINT,
    fetched_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (base_ym, district_code, hub_code),
    KEY ix_hub_rank_area_month (area_code, base_ym, attraction_id, hub_rank),
    KEY ix_hub_rank_attraction (attraction_id),
    CONSTRAINT fk_hub_rank_attraction FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE SET NULL,
    CONSTRAINT ck_hub_rank_positive CHECK (hub_rank BETWEEN 1 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
