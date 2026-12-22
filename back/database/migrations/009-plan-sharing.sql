CREATE TABLE IF NOT EXISTS plan_share_links (
    share_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    access_role VARCHAR(6) NOT NULL,
    expires_at DATETIME NOT NULL,
    CONSTRAINT ck_plan_share_role CHECK (access_role IN ('VIEWER', 'EDITOR')),
    FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS plan_share_members (
    share_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    PRIMARY KEY (share_id, member_id),
    KEY ix_plan_share_member (member_id),
    FOREIGN KEY (share_id) REFERENCES plan_share_links (share_id) ON DELETE CASCADE,
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
