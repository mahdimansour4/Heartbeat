ALTER TABLE monitors ADD COLUMN next_check_at timestamptz NOT NULL DEFAULT now();

-- Partial: the scheduler reads this every second and never wants paused monitors
CREATE INDEX monitors_due_idx ON monitors (next_check_at) WHERE enabled;

CREATE EXTENSION IF NOT EXISTS timescaledb;

CREATE TABLE check_results (
    -- When the check was scheduled, not when it ran, so a redelivered check maps to the same row
    time             timestamptz NOT NULL,
    -- No foreign key: a result may arrive just after its monitor is deleted, and must not fail its whole batch
    monitor_id       uuid        NOT NULL,
    region           text        NOT NULL,
    success          boolean     NOT NULL,
    status_code      integer,
    response_time_ms integer,
    error            text,
    -- Makes writes idempotent, and in this order also serves "latest results of a monitor"
    PRIMARY KEY (monitor_id, time, region)
);

SELECT create_hypertable('check_results', by_range('time', INTERVAL '1 day'), create_default_indexes => false);
