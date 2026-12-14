-- Results of checks requested before this moment describe the old settings and must not open incidents
ALTER TABLE monitors ADD COLUMN settings_changed_at timestamptz NOT NULL DEFAULT now();

-- What each region last reported about a monitor
CREATE TABLE monitor_region_states (
    monitor_id uuid        NOT NULL REFERENCES monitors (id) ON DELETE CASCADE,
    region     text        NOT NULL,
    checked_at timestamptz NOT NULL,
    success    boolean     NOT NULL,
    error      text,
    PRIMARY KEY (monitor_id, region)
);

CREATE TABLE incidents (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    org_id      uuid        NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    monitor_id  uuid        NOT NULL REFERENCES monitors (id) ON DELETE CASCADE,
    started_at  timestamptz NOT NULL,
    resolved_at timestamptz,
    cause       text        NOT NULL
);

-- The last line of defence: even a bug in the application cannot open two incidents for one outage
CREATE UNIQUE INDEX incidents_one_open_per_monitor_idx ON incidents (monitor_id) WHERE resolved_at IS NULL;
CREATE INDEX incidents_monitor_id_idx ON incidents (monitor_id);
CREATE INDEX incidents_org_id_started_at_idx ON incidents (org_id, started_at DESC);

CREATE TABLE incident_events (
    id          uuid        PRIMARY KEY DEFAULT uuidv7(),
    incident_id uuid        NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    type        text        NOT NULL CHECK (type IN ('OPENED', 'REGION_DOWN', 'REGION_UP', 'RESOLVED')),
    region      text,
    message     text,
    occurred_at timestamptz NOT NULL
);

CREATE INDEX incident_events_incident_id_idx ON incident_events (incident_id);
