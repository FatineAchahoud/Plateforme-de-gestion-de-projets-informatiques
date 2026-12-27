-- issue-service : schéma de référence de la base issue_db (PostgreSQL)
-- Comme dans les autres services, Hibernate (ddl-auto: update) crée ces tables au démarrage.
-- Ce fichier sert de documentation, ou à créer les tables à la main :
--   psql -U postgres -d issue_db -f schema-v1.sql

CREATE TABLE IF NOT EXISTS issues (
    id           BIGSERIAL PRIMARY KEY,
    project_id   BIGINT       NOT NULL,
    reporter_id  BIGINT       NOT NULL,
    assignee_id  BIGINT,
    title        VARCHAR(150) NOT NULL,
    description  TEXT,
    category     VARCHAR(20)  NOT NULL,
    priority     VARCHAR(20)  NOT NULL,
    status       VARCHAR(20)  NOT NULL,
    created_at   TIMESTAMP    NOT NULL,
    updated_at   TIMESTAMP    NOT NULL,
    resolved_at  TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_issues_project ON issues (project_id);

-- Une ligne par modification : quel champ, ancienne valeur, nouvelle valeur, qui, quand
CREATE TABLE IF NOT EXISTS issue_history (
    id          BIGSERIAL PRIMARY KEY,
    issue_id    BIGINT      NOT NULL,
    field       VARCHAR(30) NOT NULL,
    old_value   TEXT,
    new_value   TEXT,
    changed_by  BIGINT      NOT NULL,
    changed_at  TIMESTAMP   NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_issue_history_issue ON issue_history (issue_id);
