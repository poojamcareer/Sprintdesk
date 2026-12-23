CREATE TABLE comments (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    issue_id    UUID          NOT NULL REFERENCES issues(id) ON DELETE CASCADE,
    author_id   UUID          NOT NULL REFERENCES users(id),
    body        VARCHAR(5000) NOT NULL,
    edited      BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_comments_issue_created ON comments(issue_id, created_at);

CREATE TABLE labels (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    workspace_id  UUID        NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    name          VARCHAR(50) NOT NULL,
    color         VARCHAR(7)  NOT NULL CHECK (color ~ '^#[0-9A-F]{6}$'),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX uq_label_name ON labels(workspace_id, lower(name));

CREATE TABLE issue_labels (
    issue_id  UUID NOT NULL REFERENCES issues(id) ON DELETE CASCADE,
    label_id  UUID NOT NULL REFERENCES labels(id) ON DELETE CASCADE,
    PRIMARY KEY (issue_id, label_id)
);

CREATE INDEX idx_issue_labels_label_id ON issue_labels(label_id);