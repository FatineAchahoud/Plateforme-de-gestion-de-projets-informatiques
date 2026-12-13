# Tableaux de bord et gestion des problèmes (partie de Hafsa)

Deux microservices et un module du client JavaFX :

| Élément | Port | Base de données | Rôle |
|---|---:|---|---|
| `issue-service` | 8085 | `issue_db` (PostgreSQL) | Déclarer, suivre, assigner les problèmes ; historique de chaque modification |
| `dashboard-service` | 8084 | **aucune** | Calcule les statistiques à la demande à partir de project-, task- et issue-service |
| `desktop-client` → module « Tableau de bord » | — | — | Onglets **Statistiques** et **Problèmes** |

```
desktop-client (JavaFX)
   ├── GET/POST/PUT/DELETE /api/issues...      ──► issue-service :8085 ──► issue_db
   │                                                    └── GET /api/projects/{id}, /members ──► project-service :8082
   ├── GET /api/dashboard/...                  ──► dashboard-service :8084
   │                                                    ├── project-service :8082 (projets, rôle, membres)
   │                                                    ├── task-service    :8083 (tâches)
   │                                                    └── issue-service   :8085 (statistiques des problèmes)
   └── GET /api/projects, /members             ──► project-service :8082
```

Règles d'architecture respectées : une base par service, aucun accès à la base d'un autre service,
échanges uniquement en REST/JSON avec des DTO (aucune entité JPA partagée).

---

## 1. Identité et droits

Chaque requête doit porter l'identité de l'utilisateur, comme dans project-service et integration-service :

- `Authorization: Bearer <JWT>` signé par auth-service (lu avec `JWT_SECRET`), **ou**
- `X-User-Id: <id>` (utilisé par la gateway et, pour l'instant, par le client desktop qui n'a pas encore d'écran de login).

Sans identité → `401`. Mes services **transmettent** cette identité à project-service, task-service et issue-service.

Le rôle `ADMIN` / `USER` est **propre à chaque projet** : il est lu à chaque requête dans
`GET /api/projects/{id}` (champ `currentUserRole`) de project-service.

### Droits sur les problèmes (vérifiés par issue-service, quel que soit l'écran)

| Action | Qui peut |
|---|---|
| Lire, lister, voir l'historique, déclarer | tout membre du projet |
| Modifier titre / description / catégorie | ADMIN du projet, ou l'auteur du problème |
| Changer la priorité | ADMIN du projet |
| Assigner / désassigner | ADMIN du projet ; l'assigné doit être **membre** du projet |
| Changer le statut | ADMIN du projet, ou le membre assigné |
| Supprimer | ADMIN du projet, ou l'auteur **tant que le statut est OPEN** |

Chaque problème renvoyé contient `canEdit`, `canChangePriority`, `canAssign`, `canChangeStatus`, `canDelete` :
l'écran s'en sert pour afficher ou cacher ses boutons, mais le serveur revérifie toujours.

### Droits sur le tableau de bord (vérifiés par dashboard-service)

- Il faut être membre du projet (sinon `403`).
- **ADMIN** : totaux du projet **et** détail par membre (`tasksPerMember`).
- **USER** : totaux du projet et ses propres tâches (`myTasks`) ; `tasksPerMember` vaut `null`.
- Vue globale : l'« activité des membres » n'est calculée que sur les projets où l'utilisateur est ADMIN.

---

## 2. issue-service — endpoints

Toutes les erreurs ont la forme `{"message": "..."}`.

| Méthode | Chemin | Corps | Réponse |
|---|---|---|---|
| POST | `/api/issues` | `{"projectId":1,"title":"...","description":"...","category":"BUG","priority":"HIGH"}` (`priority` facultative, MEDIUM par défaut) | 201 + problème |
| GET | `/api/issues?projectId=1&status=&priority=&category=&assigneeId=&search=` | — | liste (filtres facultatifs ; `search` cherche dans titre et description) |
| GET | `/api/issues/{id}` | — | problème |
| PUT | `/api/issues/{id}` | `{"title":"...","description":"...","category":"BUG","priority":"HIGH"}` | problème |
| DELETE | `/api/issues/{id}` | — | 204 (l'historique est supprimé avec lui) |
| PUT | `/api/issues/{id}/assignee` | `{"assigneeId":3}` ou `{"assigneeId":null}` | problème |
| PUT | `/api/issues/{id}/status` | `{"status":"IN_PROGRESS"}` | problème |
| GET | `/api/issues/{id}/history` | — | liste chronologique |
| GET | `/api/issues/stats?projectId=1` | — | `total`, `open`, `unassigned`, `byStatus`, `byPriority`, `byCategory` |

Valeurs : catégorie `BUG, TECHNIQUE, ORGANISATION, AUTRE` ; priorité `LOW, MEDIUM, HIGH, CRITICAL` ;
statut `OPEN, IN_PROGRESS, RESOLVED, CLOSED`. `resolvedAt` est rempli au premier passage à RESOLVED/CLOSED
et vidé si le problème est rouvert.

Codes d'erreur : `400` données invalides ou assigné non membre · `401` pas d'identité · `403` pas membre / pas le droit ·
`404` problème ou projet introuvable · `502` project-service injoignable (**aucune opération n'est faite sans vérification**).

Historique : une ligne par champ modifié (`creation`, `title`, `description`, `category`, `priority`, `status`, `assignee`)
avec ancienne valeur, nouvelle valeur, auteur (`changedBy`) et date. La modification et son historique sont
enregistrés dans **la même transaction**.

Schéma de la base : `issue-service/src/main/resources/db/schema-v1.sql` (tables `issues` et `issue_history`).
Comme les autres services du dépôt, Hibernate crée les tables au démarrage (`ddl-auto: update`).

---

## 3. dashboard-service — endpoints et calculs

| Méthode | Chemin | Contenu |
|---|---|---|
| GET | `/api/dashboard/overview` | nombre de projets, en cours (`IN_PROGRESS`), terminés (`COMPLETED`), projets par statut, tâches par statut, progression globale, mes tâches, activité des membres (projets où je suis ADMIN), problèmes ouverts, progression de chaque projet |
| GET | `/api/dashboard/projects/{projectId}` | total, terminées, en cours, non commencées, en retard, progression %, tâches par statut, mes tâches, tâches par membre (ADMIN), problèmes par statut et par priorité |

Règles de calcul (classe `TaskStatistics`) :

| Statut task-service | Catégorie |
|---|---|
| `TO_DO` | non commencée |
| `IN_PROGRESS`, `IN_REVIEW` | en cours |
| `DONE` | terminée |
| autre / absent | **inconnue** : comptée dans le total, signalée dans `unknownStatuses`, jamais d'erreur |

- Progression (%) = `DONE / total × 100`, arrondie ; **0 % s'il n'y a aucune tâche** (pas de division par zéro).
- En retard = `dueDate < aujourd'hui` **et** statut ≠ `DONE` (une tâche due aujourd'hui n'est pas en retard).

Robustesse :

- task-service ne répond pas → `tasksAvailable: false`, chiffres de tâches à 0, **les statistiques de projets et de problèmes restent** ; `warnings` explique pourquoi.
- issue-service ne répond pas → `issuesAvailable: false`.
- project-service ne répond pas → `502` (on ne peut pas vérifier les droits).
- Délais d'attente courts (2 s connexion, 5 s réponse) pour ne pas bloquer l'écran.
- Mode démonstration `dashboard.demo-tasks` (variable `DASHBOARD_DEMO_TASKS`), **désactivé par défaut** : si task-service ne répond pas, des tâches fictives sont utilisées et la réponse porte `demo: true` ; l'écran affiche « Données de démonstration ».

Contrat attendu de task-service : `GET {TASK_SERVICE_URL}{TASK_SERVICE_TASKS_PATH}?projectId={id}` → tableau de `TaskResponse`
(`id, title, status, assigneeId, dueDate, projectId...`). Une page `{"content":[...]}` ou `{"items":[...]}` est aussi acceptée.

---

## 4. Variables d'environnement

| Variable | Service | Défaut | Rôle |
|---|---|---|---|
| `JWT_SECRET` | les deux | **obligatoire** (aucun défaut) | même secret qu'auth-service |
| `DB_URL` | issue | `jdbc:postgresql://localhost:5432/issue_db` | base issue_db |
| `DB_USER` | issue | `postgres` | |
| `DB_PASSWORD` | issue | **obligatoire** | |
| `TRUST_GATEWAY_HEADERS` | les deux | `true` | accepter `X-User-Id` |
| `PROJECT_SERVICE_URL` | les deux | `http://localhost:8082` | |
| `TASK_SERVICE_URL` | dashboard | `http://localhost:8083` | |
| `TASK_SERVICE_TASKS_PATH` | dashboard | `/api/tasks` | chemin de la liste des tâches |
| `ISSUE_SERVICE_URL` | dashboard | `http://localhost:8085` | |
| `DASHBOARD_DEMO_TASKS` | dashboard | `false` | données de démonstration |

Aucun mot de passe ni secret n'est écrit dans le code.

---

## 5. Lancer en local

1. PostgreSQL dans Docker (une seule fois) :
   ```
   docker run --name tesserae-postgres -e POSTGRES_PASSWORD=postgres -p 5432:5432 -d postgres:16
   docker exec -it tesserae-postgres psql -U postgres -c "CREATE DATABASE issue_db;"
   docker exec -it tesserae-postgres psql -U postgres -c "CREATE DATABASE project_db;"
   ```
2. Dans IntelliJ, pour chaque service (`ProjectServiceApplication`, `IssueServiceApplication`, `DashboardServiceApplication`) :
   *Run → Edit Configurations → Environment variables* :
   `DB_PASSWORD=postgres;JWT_SECRET=une-longue-cle-secrete-de-32-caracteres-min`
3. Lancer project-service (8082), issue-service (8085), dashboard-service (8084), puis `DesktopApplication`.
4. Dans l'application : module **Tableau de bord**. L'utilisateur se choisit en haut à droite (champ temporaire).

Tests : `mvn -pl issue-service,dashboard-service -am test` depuis la racine.

Docker (depuis la racine du dépôt) :
```
docker build -f issue-service/Dockerfile -t issue-service .
docker build -f dashboard-service/Dockerfile -t dashboard-service .
```

Extrait proposé pour le futur `docker-compose.yml` (fichier géré par Abdelali — à intégrer par lui) :
```yaml
  issue-service:
    build: { context: ., dockerfile: issue-service/Dockerfile }
    ports: ["8085:8085"]
    environment:
      DB_URL: jdbc:postgresql://postgres:5432/issue_db
      DB_PASSWORD: ${DB_PASSWORD}
      JWT_SECRET: ${JWT_SECRET}
      PROJECT_SERVICE_URL: http://project-service:8082
  dashboard-service:
    build: { context: ., dockerfile: dashboard-service/Dockerfile }
    ports: ["8084:8084"]
    environment:
      JWT_SECRET: ${JWT_SECRET}
      PROJECT_SERVICE_URL: http://project-service:8082
      TASK_SERVICE_URL: http://task-service:8083
      ISSUE_SERVICE_URL: http://issue-service:8085
```

---

## 6. Écrans JavaFX

Paquets `com.team.desktop.dashboard` et `com.team.desktop.issue`, branchés dans le module « Tableau de bord »
(`DesktopApplication`). Tous les appels HTTP passent par `FxAsync` (jamais sur le fil de l'interface).
La page se recharge à chaque affichage et avec le bouton **Actualiser**.

- **Statistiques** : vue globale ou par projet ; cartes de chiffres, barre de progression, camembert des tâches par statut,
  barres empilées par membre (ADMIN), barres des problèmes par priorité ; messages pour chargement, service arrêté,
  données vides, tâches indisponibles et données de démonstration.
- **Problèmes** : choix du projet, table, filtres (statut, priorité, catégorie, assigné), recherche, déclaration,
  panneau de détail (modifier, changer le statut, assigner, supprimer) et historique. Les boutons suivent les droits `can...`.

---

## 7. Choix et limites

- Les filtres de la liste sont appliqués en Java après lecture des problèmes du projet (simple à expliquer ; suffisant pour un projet universitaire).
- Pas de pièces jointes sur les problèmes (le cahier des charges dit « éventuelles ») : non faites pour ne pas fragiliser le reste.
- task-service n'a pas encore de contrôleur : le chemin est configurable et l'écran affiche « Tâches indisponibles » en attendant.
- Pas de gateway ni de docker-compose dans le dépôt pour l'instant (travail d'Abdelali).
