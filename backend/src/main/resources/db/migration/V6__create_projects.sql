CREATE TABLE projects (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id  UUID          NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    project_key   VARCHAR(10)   NOT NULL,
    name          VARCHAR(100)  NOT NULL,
    description   VARCHAR(2000),
    archived      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_by    UUID          NOT NULL REFERENCES users(id),
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_project_key UNIQUE (workspace_id, project_key),
    CONSTRAINT chk_project_key CHECK (project_key ~ '^[A-Z][A-Z0-9]{1,9}$')
);