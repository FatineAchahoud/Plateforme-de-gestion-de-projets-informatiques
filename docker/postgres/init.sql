-- Joué UNE SEULE FOIS, au premier démarrage de PostgreSQL (quand le volume est vide)
-- Les tables sont créées par Hibernate, sauf celles de collaboration-service (scripts de son dossier db)
\set ON_ERROR_STOP on
\getenv db_password POSTGRES_PASSWORD

CREATE DATABASE auth_db;
CREATE DATABASE project_db;
CREATE DATABASE task_db;
CREATE DATABASE issue_db;
CREATE DATABASE diagram_db;
CREATE DATABASE integration_db;

-- collaboration-service exige son propre utilisateur
CREATE ROLE collaboration_app LOGIN PASSWORD :'db_password';
CREATE DATABASE collaboration_db OWNER collaboration_app;
\connect collaboration_db collaboration_app
\i /collaboration-schema/schema-v1.sql
\i /collaboration-schema/schema-v2.sql
\i /collaboration-schema/schema-v3.sql
