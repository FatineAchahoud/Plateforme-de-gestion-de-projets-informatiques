# Project Service (`project-service`) — API & Integration Guide

**Owner:** Rabie  
**Port:** `8082` · **Database:** PostgreSQL `project_db`  
**Interactive Docs (Swagger UI):** `http://localhost:8082/swagger-ui.html`  
**OpenAPI JSON:** `http://localhost:8082/v3/api-docs`  
**Health Check:** `http://localhost:8082/actuator/health`

---

## 1. Authentication Contract

All `/api/projects/**`, `/api/invitations/**`, and `/api/tech-stacks/**` endpoints require authentication via **either**:

1. **Bearer JWT** (issued by `auth-service` using the shared `JWT_SECRET`):
   ```http
   Authorization: Bearer <jwt_token>
   ```
   Supported claims: `userId` (or `id` / `uid` / numeric `sub`), `email` (or email `sub`), `role` (`USER` / `ADMIN`).

2. **API Gateway / Local Dev Headers** (enabled when `TRUST_GATEWAY_HEADERS=true`):
   ```http
   X-User-Id: 1
   X-User-Email: rabie@team.com
   X-User-Role: USER
   ```

> **Per-project roles:** Every project has its own member roles (`ADMIN` / `USER`). A user can be `ADMIN` in one project and `USER` in another.

---

## 2. REST Endpoints Reference

### Projects (`/api/projects`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/projects` | Auth | Create a project (creator becomes `ADMIN`). Optional `techStackIds`. |
| `GET` | `/api/projects` | Auth | List current user's projects. Supports `?status=&search=&techStackId=&role=&page=0&size=10&sortBy=createdAt&direction=desc`. |
| `GET` | `/api/projects/{projectId}` | Member | Get full project details, member count, tech stacks, and caller's role. |
| `PUT` | `/api/projects/{projectId}` | Project `ADMIN` | Update project name, description, status, start date, and deadline. |
| `PATCH` | `/api/projects/{projectId}/status` | Project `ADMIN` | Update project status (`PLANNING`, `IN_PROGRESS`, `ON_HOLD`, `COMPLETED`, `ARCHIVED`). |
| `DELETE` | `/api/projects/{projectId}` | Project `ADMIN` | Delete project and cascade its memberships, invitations, and stack links. |

### Team Members & Roles (`/api/projects/{projectId}/members`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/projects/{projectId}/members` | Member | List all members of the project with their `projectRole` and `joinedAt`. |
| `POST` | `/api/projects/{projectId}/members` | Project `ADMIN` | Directly add a user by `userId` (+ optional `userEmail` and `projectRole`). |
| `PATCH` | `/api/projects/{projectId}/members/{userId}/role` | Project `ADMIN` | Promote (`USER` → `ADMIN`) or demote (`ADMIN` → `USER`). Blocks demoting the last `ADMIN`. |
| `DELETE` | `/api/projects/{projectId}/members/{userId}` | Project `ADMIN` | Remove a member. Blocks removing the last `ADMIN`. |
| `POST` | `/api/projects/{projectId}/members/leave` | Member | Leave the project. Sole `ADMIN` must promote another `ADMIN` or delete the project first. |

### Invitations (`/api/projects/{projectId}/invitations` & `/api/invitations`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `POST` | `/api/projects/{projectId}/invitations/email` | Project `ADMIN` | Send a single-use targeted email invitation with expiration (`expiresInDays`, default 7). |
| `POST` | `/api/projects/{projectId}/invitations/link` | Project `ADMIN` | Generate a reusable shareable invite link/token valid until expiration or cancellation. |
| `GET` | `/api/projects/{projectId}/invitations` | Project `ADMIN` | List project invitations (optional `?status=PENDING`). |
| `DELETE` | `/api/projects/{projectId}/invitations/{invitationId}` | Project `ADMIN` | Cancel/revoke a pending invitation. |
| `GET` | `/api/invitations/my` | Auth (email) | List pending email invitations addressed to the current user. |
| `GET` | `/api/invitations/token/{token}` | Auth | Preview invitation details (project name, role, status, expiration) before responding. |
| `POST` | `/api/invitations/token/{token}/accept` | Auth / Invitee | Accept an email or link invitation and join the project atomically. |
| `POST` | `/api/invitations/token/{token}/reject` | Invitee | Decline a targeted email invitation. |

### Tech Stacks (`/api/tech-stacks` & `/api/projects/{projectId}/tech-stacks`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/tech-stacks` | Auth | Browse seeded + custom catalog (optional `?category=&search=`). |
| `POST` | `/api/tech-stacks` | Auth | Add a new custom technology (case-insensitive duplicate protection). |
| `GET` | `/api/projects/{projectId}/tech-stacks` | Member | List tech stacks attached to a project. |
| `PUT` | `/api/projects/{projectId}/tech-stacks` | Project `ADMIN` | Replace all tech stacks of a project in one call. |
| `POST` | `/api/projects/{projectId}/tech-stacks/{stackId}` | Project `ADMIN` | Attach a tech stack to a project. |
| `DELETE` | `/api/projects/{projectId}/tech-stacks/{stackId}` | Project `ADMIN` | Detach a tech stack from a project. |

### Dashboard Statistics (`/api/projects`)
| Method | Endpoint | Access | Description |
| --- | --- | --- | --- |
| `GET` | `/api/projects/stats` | Auth | Global counts across the user's projects (total, per status, overdue, admin vs member, tech stack usage). |
| `GET` | `/api/projects/{projectId}/summary` | Member | Single-project summary (status, dates, overdue flag, member count, admin count, tech stacks). |

---

## 3. Inter-Service Integration API (For Teammates)

Other microservices (`task-service`, `dashboard-service`, `issue-service`, `diagram-service`, `collaboration-service`, `integration-service`) can call these internal endpoints directly over the service network (`http://project-service:8082`):

| Endpoint | Use Case | Example Response |
| --- | --- | --- |
| `GET /api/internal/projects/{projectId}/exists` | Verify project exists | `{"projectId": 1, "exists": true}` |
| `GET /api/internal/projects/{projectId}/members/{userId}/access` | Authorize any action in 1 call (tasks, issues, diagrams, chat, GitHub) | `{"projectId": 1, "userId": 2, "projectExists": true, "member": true, "admin": false, "role": "USER"}` |
| `GET /api/internal/projects/{projectId}/member-ids` | Get assignable user IDs for a project | `[1, 2, 3]` |
| `GET /api/internal/projects/user/{userId}/project-ids` | Get all project IDs accessible to a user | `[1, 4]` |
| `GET /api/internal/projects/{projectId}/summary` | Individual project dashboard aggregation | Project summary JSON |
| `GET /api/internal/projects/user/{userId}/stats` | Global dashboard aggregation | Project stats JSON |

### Suggested Spring Cloud Gateway Routes (`gateway :8080`)
```yaml
- id: project-service
  uri: http://project-service:8082
  predicates:
    - Path=/api/projects/**,/api/invitations/**,/api/tech-stacks/**
```

---

## 4. Running & Testing Locally

1. Ensure PostgreSQL has database `project_db`:
   ```sql
   CREATE DATABASE project_db;
   ```
2. Run tests (self-contained using H2 — no PostgreSQL needed):
   ```bash
   mvn -pl project-service test
   ```
3. Run the service (Java 21):
   ```bash
   mvn -pl project-service spring-boot:run
   ```
4. Open Swagger UI: `http://localhost:8082/swagger-ui.html`
5. Build Docker image from repository root:
   ```bash
   docker build -f project-service/Dockerfile -t gestion-projets/project-service:1.0.0 .
   ```
