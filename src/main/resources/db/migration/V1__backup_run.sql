CREATE TABLE IF NOT EXISTS {prefix}run (
    id         VARCHAR(80)  NOT NULL,
    set_name   VARCHAR(32)  NOT NULL,
    started_at BIGINT       NOT NULL,
    ended_at   BIGINT       NOT NULL,
    state      VARCHAR(16)  NOT NULL,
    bytes      BIGINT       NOT NULL,
    storages   VARCHAR(255) NOT NULL,
    detail     VARCHAR(500) NOT NULL,
    PRIMARY KEY (id)
);
