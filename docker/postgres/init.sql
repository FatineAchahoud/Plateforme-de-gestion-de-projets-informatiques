-- PostgreSQL executes this script only when the data volume is initialized.
-- Each microservice owns its own database.

SELECT 'CREATE DATABASE auth_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'auth_db')\gexec

SELECT 'CREATE DATABASE project_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'project_db')\gexec

SELECT 'CREATE DATABASE task_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'task_db')\gexec

SELECT 'CREATE DATABASE dashboard_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'dashboard_db')\gexec

SELECT 'CREATE DATABASE issue_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'issue_db')\gexec

SELECT 'CREATE DATABASE diagram_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'diagram_db')\gexec

SELECT 'CREATE DATABASE collaboration_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'collaboration_db')\gexec

SELECT 'CREATE DATABASE integration_db'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'integration_db')\gexec
