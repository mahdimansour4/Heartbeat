CREATE TABLE organizations (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    name       text        NOT NULL,
    slug       text        NOT NULL UNIQUE,
    plan       text        NOT NULL DEFAULT 'FREE',
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    -- GitHub's numeric id: stable, unlike the login name, which users can change
    github_id  bigint      NOT NULL UNIQUE,
    -- nullable: GitHub users may keep their email private
    email      text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE memberships (
    org_id     uuid        NOT NULL REFERENCES organizations (id) ON DELETE CASCADE,
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    role       text        NOT NULL CHECK (role IN ('OWNER', 'ADMIN', 'MEMBER')),
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (org_id, user_id)
);

-- The primary key covers lookups by org; this one covers "which orgs is this user in?"
CREATE INDEX memberships_user_id_idx ON memberships (user_id);
