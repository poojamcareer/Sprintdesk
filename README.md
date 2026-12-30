# SprintDesk

A multi-tenant project and issue tracker inspired by Jira, built to practise production-style full-stack engineering: secure authentication, role-based access control, tenant isolation, and a typed React frontend.

> **Status:** work in progress. The core product (auth, workspaces, projects, issues, comments, labels, Kanban board) is working and tested. Real-time updates, caching, background jobs, Docker, CI/CD and deployment are planned (see [Roadmap](#roadmap)).


## Screenshots

| Projects | Issue list |
|---|---|
| ![Projects](docs/screenshots/workspace-projects.png) | ![Issue list](docs/screenshots/issue-list.png) |
| **Issue detail** | **Kanban board** |
| ![Issue detail](docs/screenshots/issue-detail.png) | ![Board](docs/screenshots/board.png) |

## Features

- **Authentication:** registration and login, BCrypt password hashing, short-lived JWT access tokens, rotating refresh tokens with reuse detection, profile and password change
- **Workspaces and roles:** Owner, Admin, Member and Viewer roles with rank rules (you can only manage people below you), ownership transfer, leave and delete
- **Invitations:** single-use, expiring tokens bound to the invited email address
- **Projects:** create, archive, unarchive and delete (archive first); archived projects are read-only
- **Issues:** project-scoped keys like `WEB-12`, type, priority, status, assignee, due date; filters, case-insensitive search, sorting and pagination
- **Comments and labels:** author-only editing, admin moderation, workspace-level labels with colours
- **Kanban board:** drag and drop between columns with optimistic updates that roll back if the server refuses
- **Real-time collaboration:** changes appear live for teammates over WebSocket and STOMP, delivered per user to current workspace members only
- **Notifications:** an in-app inbox with a live unread badge for assignments, comments and status changes on issues you report or work on

## Tech stack

| Layer | Technology |
|---|---|
| Backend | Java 21, Spring Boot 4, Spring Security, Spring Data JPA (Hibernate), Bean Validation |
| Database | PostgreSQL with Flyway migrations |
| Frontend | React 19, TypeScript, Vite, React Router, TanStack Query, Tailwind CSS, dnd kit |
| Testing | JUnit 5 and MockMvc integration tests (backend); Vitest and Testing Library (frontend) |

## Architecture

```mermaid
flowchart LR
    Browser["React + TypeScript SPA"] -->|"/api (Bearer token, refresh cookie)"| Security
    subgraph Backend["Spring Boot modular monolith"]
        Security["Security filter chain: JWT"] --> Controllers --> Services --> Repositories
    end
    Repositories --> DB[("PostgreSQL, schema managed by Flyway")]
```

The backend is a modular monolith organised by feature (`auth`, `workspace`, `invitation`, `project`, `issue`, `comment`, `label`), each with controller, service, repository and DTO layers. Entities are never returned directly from the API.

## Data model

```mermaid
erDiagram
    USERS ||--o{ REFRESH_TOKENS : has
    USERS ||--o{ WORKSPACE_MEMBERS : "joins as"
    WORKSPACES ||--o{ WORKSPACE_MEMBERS : has
    WORKSPACES ||--o{ INVITATIONS : issues
    WORKSPACES ||--o{ PROJECTS : contains
    WORKSPACES ||--o{ LABELS : owns
    PROJECTS ||--o{ ISSUES : contains
    ISSUES ||--o{ COMMENTS : has
    ISSUES ||--o{ ISSUE_LABELS : "tagged with"
    LABELS ||--o{ ISSUE_LABELS : "applied as"
    USERS ||--o{ ISSUES : "reports or is assigned"
    WORKSPACE_MEMBERS {
        uuid id PK
        varchar role "OWNER, ADMIN, MEMBER or VIEWER"
    }
    ISSUES {
        uuid id PK
        bigint issue_number "unique per project"
        varchar status
        varchar priority
    }
```

## Security design

- Passwords hashed with BCrypt; the login error is identical for an unknown email and a wrong password
- Access tokens last 15 minutes and are kept **in memory** in the browser; refresh tokens are random values stored **hashed** in the database and sent as an `HttpOnly`, `SameSite=Lax` cookie scoped to `/api/auth`
- Refresh tokens rotate on every use. Replaying an old one is treated as theft and revokes all of that user's sessions
- **Tenant isolation:** every workspace-scoped endpoint starts with one central permission check, and repository lookups always filter by workspace. Non-members get `404`, never `403`, so the existence of a workspace is not revealed
- Cross-tenant references (assignees, labels, invitation ids) are rejected with the same error as nonexistent ones
- Dynamic search queries use bound parameters, `LIKE` wildcards are escaped, and sort fields come from a whitelist
- The UI hides actions your role cannot perform, but the server enforces every rule

## API overview

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `/login`, `/refresh`, `/logout`; `GET`, `PATCH /api/users/me`; `POST /api/users/me/password` |
| Workspaces | `GET`, `POST /api/workspaces`; `GET`, `PATCH`, `DELETE /api/workspaces/{id}`; members, leave, transfer-ownership |
| Invitations | `POST`, `GET`, `DELETE /api/workspaces/{id}/invitations`; `POST /api/invitations/accept` |
| Projects | `GET`, `POST`, `PUT`, `DELETE /api/workspaces/{id}/projects`; `POST .../archive`, `.../unarchive` |
| Issues | `GET`, `POST`, `PUT`, `DELETE .../projects/{id}/issues`; `PATCH .../status`; `PUT .../assignee`, `.../labels` |
| Comments | `GET`, `POST`, `PUT`, `DELETE .../issues/{number}/comments` |
| Labels | `GET`, `POST`, `PUT`, `DELETE /api/workspaces/{id}/labels` |

## Run it locally (Windows)

Prerequisites: JDK 21, PostgreSQL, Node.js LTS.

```powershell
# 1. Create the databases (one for development, one for tests)
psql -U postgres -c "CREATE USER sprintdesk_user WITH PASSWORD 'choose-a-password';"
psql -U postgres -c "CREATE DATABASE sprintdesk OWNER sprintdesk_user;"
psql -U postgres -c "CREATE DATABASE sprintdesk_test OWNER sprintdesk_user;"

# 2. Set the secrets as environment variables (never commit them)
setx SPRINTDESK_DB_PASSWORD "choose-a-password"
$bytes = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
setx SPRINTDESK_JWT_SECRET ([Convert]::ToBase64String($bytes))
# open a new terminal so the variables are visible

# 3. Start the backend on port 8081
.\run-backend.ps1

# 4. In a second terminal, start the frontend
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The dev server proxies `/api` to the backend.

## Tests

```powershell
cd backend;  .\mvnw test      # 83 integration tests against a real PostgreSQL (needs the sprintdesk_test database)
cd frontend; npm test         # unit and component tests with Vitest
```

Backend tests include tenant-isolation checks for every feature, a concurrency test that creates issues in parallel and verifies no duplicate numbers, and token-rotation tests.
## Real-time design
### Notification rules

| Event | Who is notified |
|---|---|
| Issue assigned (on creation or later) | The new assignee |
| Status changed | The reporter and the assignee |
| Comment added | The reporter and the assignee |

Never the person who did it, never twice for the same person, and only people who are currently members of the workspace. Notifications are saved in the same database transaction as the change, and the live signal is sent only after the commit. The inbox shows only notifications from workspaces you are still a member of.

```mermaid
sequenceDiagram
    participant A as Alice (browser)
    participant API as REST API
    participant DB as PostgreSQL
    participant WS as WebSocket (STOMP)
    participant B as Bob (browser)
    A->>API: PATCH issue status
    API->>DB: commit
    API-->>A: 200 OK
    API->>WS: event (ids only) for each current member
    WS-->>B: /user/queue/events
    B->>API: refetch the board (authorized per request)
```

- The JWT travels in the STOMP `CONNECT` frame, and the connection is refused without a valid token
- Events go to **per-user queues**, never to shared topics, and recipients are computed from the database when the event is sent, so removed members stop receiving immediately
- Events are **signals that carry ids only**. Clients re-read data through REST, which re-checks permissions
- Client `SEND` frames are rejected and clients may only subscribe to their own queue
- Events are published only after a write request succeeds, so a failed request announces nothing

## Known limitations

- Invitation links are shown in the UI and copied by hand, because email sending is not built yet
- Cards cannot be reordered within a column (that needs a persisted position)
- The board shows at most 100 issues (the API page limit)
- Two browser tabs refreshing at the same instant can end the session, which is the cost of strict refresh-token reuse detection
- The in-memory message broker works for a single server instance; several instances would need an external broker
- An open socket keeps the identity it connected with until it reconnects (events still reach only current workspace members)
- WebSocket heartbeats are not enabled yet (to be added with deployment behind a proxy)
- Notifications have no @mentions, no email delivery, no per-user preferences and no automatic cleanup of old ones

## Roadmap

- [✔️] Real-time updates over WebSocket and STOMP
- [✔️ ] Activity log and in-app notifications
- [ ] Redis caching and rate limiting, RabbitMQ for background notifications
- [ ] OpenAPI documentation
- [ ] Docker, CI/CD with GitHub Actions, and deployment

## Project structure

```
Sprintdesk/
├── backend/            Spring Boot application (Flyway migrations in src/main/resources/db/migration)
├── frontend/           React application (src/api, auth, components, lib, pages)
├── docs/screenshots/
└── run-backend.ps1     Starts the backend on port 8081 for development
```