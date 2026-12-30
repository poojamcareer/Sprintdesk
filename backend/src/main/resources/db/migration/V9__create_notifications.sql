CREATE TABLE notifications (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id  UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workspace_id  UUID         NOT NULL REFERENCES workspaces(id) ON DELETE CASCADE,
    project_id    UUID         NOT NULL,
    issue_id      UUID         NOT NULL REFERENCES issues(id) ON DELETE CASCADE,
    issue_number  BIGINT       NOT NULL,
    issue_key     VARCHAR(30)  NOT NULL,
    issue_title   VARCHAR(200) NOT NULL,
    type          VARCHAR(30)  NOT NULL CHECK (type IN ('ISSUE_ASSIGNED', 'STATUS_CHANGED', 'COMMENT_ADDED')),
    detail        VARCHAR(30),
    actor_id      UUID REFERENCES users(id) ON DELETE SET NULL,
    read_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_notifications_recipient_created ON notifications(recipient_id, created_at DESC);
CREATE INDEX idx_notifications_unread ON notifications(recipient_id) WHERE read_at IS NULL;
CREATE INDEX idx_notifications_workspace ON notifications(workspace_id);
CREATE INDEX idx_notifications_issue ON notifications(issue_id);