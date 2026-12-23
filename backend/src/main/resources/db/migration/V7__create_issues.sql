ALTER TABLE projects ADD COLUMN issue_counter BIGINT NOT NULL DEFAULT 0;

CREATE TABLE issues (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id    UUID          NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    issue_number  BIGINT        NOT NULL,
    title         VARCHAR(200)  NOT NULL,
    description   VARCHAR(10000),
    issue_type    VARCHAR(20)   NOT NULL CHECK (issue_type IN ('TASK', 'BUG', 'STORY', 'FEATURE')),
    priority      VARCHAR(20)   NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    status        VARCHAR(20)   NOT NULL CHECK (status IN ('BACKLOG', 'TODO', 'IN_PROGRESS', 'IN_REVIEW', 'DONE')),
    assignee_id   UUID REFERENCES users(id) ON DELETE SET NULL,
    reporter_id   UUID          NOT NULL REFERENCES users(id),
    due_date      DATE,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_issue_number UNIQUE (project_id, issue_number)
);

CREATE INDEX idx_issues_project_status   ON issues(project_id, status);
CREATE INDEX idx_issues_project_assignee ON issues(project_id, assignee_id);