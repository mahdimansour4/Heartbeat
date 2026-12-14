CREATE TABLE monitors (
    id               uuid        PRIMARY KEY DEFAULT uuidv7(),
    org_id           uuid        NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    name             text        NOT NULL,
    type             text        NOT NULL CHECK (type IN ('HTTP')),
    target           text        NOT NULL,
    interval_seconds integer     NOT NULL CHECK (interval_seconds IN (30, 60, 300)),
    timeout_ms       integer     NOT NULL CHECK (timeout_ms BETWEEN 1000 AND 20000),
    expected_status  integer     NOT NULL CHECK (expected_status BETWEEN 200 AND 599),
    enabled          boolean     NOT NULL,
    created_at       timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX monitors_org_id_idx ON monitors (org_id);
