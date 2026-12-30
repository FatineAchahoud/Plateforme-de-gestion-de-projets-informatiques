# Tesserae : Plateforme-de-gestion-de-projets-informatiques

**Tesserae en 60 secondes : chaque pièce compte.**


https://github.com/user-attachments/assets/fcb45918-47b1-4dad-9d90-ad06a100419a


## Pourquoi « Tesserae » ?

En latin, une *tessera* est la petite pièce de pierre ou de verre qui compose une mosaïque ; *tesserae* est son pluriel. Seule, une pièce ne montre pas grand-chose. Assemblées, elles forment une image.

Un projet se construit de la même façon : chaque tâche accomplie est une **tessère**, et le projet terminé est la **mosaïque**. Le travail de chacun a sa place et reste visible dans l'ensemble, d'où le slogan : **chaque pièce compte**.

## Démarrer Tesserae

Il y a deux façons de faire. **Choisissez-en une seule :**

| | Pour qui ? | À installer avant |
| --- | --- | --- |
| [**Choix 1 : avec le `.exe`**](#choix-1--avec-le-exe) | Essayer l'application sur Windows | Docker Desktop |
| [**Choix 2 : avec le code source**](#choix-2--avec-le-code-source) | Lire ou modifier le code | Docker Desktop, Git, JDK 21, Maven |

Dans les deux cas, [Docker Desktop](https://www.docker.com/products/docker-desktop/) est obligatoire : il fait tourner la base de données et les 9 services. Les commandes sont à lancer dans PowerShell.

### Choix 1 : avec le `.exe`

1. Depuis la [release v1.0.0](https://github.com/Tesserae-Hub/Tesserae/releases/tag/v1.0.0), télécharger `Tesserae-Setup.exe` et le ZIP « Source code », puis extraire le ZIP. Il sert seulement à démarrer les services.
2. Ouvrir PowerShell dans le dossier extrait et créer le fichier `.env` avec la commande de l'option A du guide [DOCKER.md](DOCKER.md).
3. Ouvrir Docker Desktop, puis démarrer les services (quelques minutes la première fois) :

```powershell
docker compose up -d --build
```

4. Attendre environ 30 secondes, puis installer Tesserae avec `Tesserae-Setup.exe` et l'ouvrir. Java est déjà inclus.
5. Créer un compte dans l'application.

### Choix 2 : avec le code source

À installer en plus de Docker Desktop : [Git](https://git-scm.com/downloads), un [JDK 21](https://adoptium.net/temurin/releases/?version=21) et [Maven](https://maven.apache.org/download.cgi).

1. Récupérer le projet :

```powershell
git clone https://github.com/Tesserae-Hub/Tesserae.git
cd Tesserae
```

2. Créer le fichier `.env` à la racine avec la commande de l'option A du guide [DOCKER.md](DOCKER.md).
3. Ouvrir Docker Desktop, puis démarrer les services (quelques minutes la première fois) :

```powershell
docker compose up -d --build
```

4. Attendre environ 30 secondes, puis lancer l'application, ou lancer la classe `Launcher` du module `desktop-client` depuis un IDE :

```powershell
mvn -f desktop-client/pom.xml javafx:run
```

5. Créer un compte dans l'application.

## Aide-mémoire Docker

Le fichier `.env` ne doit jamais être envoyé sur Git. Avant de démarrer Docker, arrêter les services lancés dans l'IDE, car ils utilisent les mêmes ports. Guide pas à pas pour l'équipe (en anglais) : [DOCKER.md](DOCKER.md).

Commandes utiles :

```cmd
docker compose ps
docker compose logs -f auth-service
docker compose down
```

`docker compose down` garde les données ; `docker compose down -v` les supprime définitivement.

Le PostgreSQL de Docker est accessible sur le port **5433** du PC, pour ne pas gêner un PostgreSQL déjà installé sur 5432.

Pour générer `JWT_SECRET` et `TOKEN_ENCRYPTION_KEY` (une valeur différente pour chacun), dans PowerShell :

```powershell
$b = New-Object byte[] 32; [Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($b); [Convert]::ToBase64String($b)
```

## Équipe

| Membre | Partie réalisée |
| --- | --- |
| Abdelali Ikharrazen | Authentification, sécurité et API Gateway |
| Rabie Lamjid | Projets et équipes |
| Nada Flilis | Tâches et tableau Kanban |
| Hafsa Yassiri | Tableaux de bord et problèmes |
| Khaoula Laanait | Communication |
| Fatine Achahoud | Diagrammes |
| Mohamed Ali Fikry | Intégration GitHub, identité visuelle et interface JavaFX commune |

## 1. Présentation du projet

Plateforme collaborative de gestion de projets informatiques : équipes, tâches, communication, tableaux de bord, diagrammes techniques et intégration GitHub.

L'application repose sur une architecture microservices, permettant de séparer les différentes fonctionnalités en services indépendants, facilitant ainsi leur développement, leur maintenance et leur évolution.

## 2. Architecture du projet

L'application est organisée autour de plusieurs microservices, chacun responsable d'un domaine fonctionnel précis.

### 2.1. Microservice Authentification et Sécurité (Abdelali)

**Responsabilités :**

- Inscription et connexion des utilisateurs.

- Authentification basée sur JWT.

- Gestion des rôles et des permissions.

- Sécurisation des accès aux différents services.

- Centralisation des requêtes via l'API Gateway.

**Technologies :** Java, Spring Boot, Spring Security, JWT.

### 2.2. Microservice Gestion des Projets et des Équipes (Rabie)

**Responsabilités :**

- Création, modification et suppression des projets.

- Gestion des membres des équipes.

- Invitation et intégration de nouveaux membres.

- Gestion des stacks technologiques utilisées dans les projets.

**Technologies :** Java, Spring Boot, REST API.

### 2.3. Microservice Gestion des Tâches (Nada)

**Responsabilités :**

- Création et gestion des tâches.

- Organisation des tâches sous forme de tableau Kanban.

- Gestion des priorités et des types de tâches.

- Affectation et auto-affectation des tâches.

- Suivi de l'historique des modifications.

**Technologies :** Java, Spring Boot, REST API.

### 2.4. Microservice Dashboards et Gestion des Problèmes (Hafsa)

**Responsabilités :**

- Affichage des statistiques des projets.

- Visualisation de la progression à travers des graphiques.

- Suivi de l'avancement des équipes.

- Déclaration et suivi des problèmes rencontrés.

- Centralisation des informations relatives aux projets.

**Technologies :** Java, Spring Boot, REST API.

### 2.5. Microservice Communication (Khaoula)

**Responsabilités :**

- Messagerie instantanée entre les membres.

- Communication en temps réel.

- Gestion des notifications.

- Communication vocale (fonctionnalité optionnelle).

**Technologies :** Java, Spring Boot, WebSocket, REST API.

### 2.6. Microservice Conception et Gestion des Diagrammes (Fatine)

**Responsabilités :**

- Création et édition graphique des diagrammes.

- Manipulation des éléments avec Drag & Drop.

- Sauvegarde et modification des diagrammes.

- Validation et publication des diagrammes.

**Technologies :** JavaFX, bibliothèque graphique JavaFX.

### 2.7. Microservice Intégration GitHub (Ali)

**Responsabilités :**

- Connexion avec les comptes et dépôts GitHub.

- Intégration avec l'API GitHub.

- Importation et exportation des données.

**Technologies :** Java, Spring Boot, GitHub REST API, PostgreSQL.

### 2.8. Identité visuelle et interface JavaFX (Ali)

Cette partie n'est pas un microservice : elle concerne l'application de bureau, commune à tous les modules.

**Responsabilités :**

- Création de l'identité de Tesserae : nom, slogan, icône et univers de la mosaïque.

- Thème commun de l'application : couleurs, polices, textures et emblèmes des modules.

- Écran d'ouverture, page d'accueil « L'atelier » et transitions animées.

- Écrans de l'intégration GitHub.

- Vidéo de présentation.

**Technologies :** Java, JavaFX, CSS JavaFX.

## 3. Technologies utilisées

| Besoin | Technologie |
| --- | --- |
| Interface Desktop | JavaFX |
| Backend | Java, Spring Boot |
| Communication entre services | REST API |
| Communication instantanée | WebSocket |
| Base de données | PostgreSQL |
| Conteneurisation | Docker, Docker Compose |
| API Gateway | Spring Cloud Gateway |
| Authentification | Spring Security, JWT |
| Intégration GitHub | GitHub REST API |
| Conception des diagrammes | Bibliothèque graphique JavaFX |

## 4. Architecture technique

L'application suit une architecture distribuée organisée autour des composants suivants :

- **Client Desktop :** interface utilisateur développée avec JavaFX.

- **API Gateway :** point d'entrée centralisé pour les requêtes vers les microservices, utilisant Spring Cloud Gateway.

- **Microservices Backend :** services indépendants développés avec Java et Spring Boot.

- **Communication REST :** échanges de données entre le client et les services.

- **WebSocket :** gestion des communications instantanées.

- **Base de données PostgreSQL :** stockage des données de l'application (une base par microservice).

- **Docker Compose :** orchestration et lancement des différents composants dans des conteneurs.

## 5. Conteneurisation et déploiement

Le projet utilise Docker et Docker Compose afin de simplifier le lancement et la gestion de l'environnement technique.

La conteneurisation permet notamment de :

- Standardiser l'environnement d'exécution.

- Faciliter le démarrage des différents services.

- Simplifier la configuration et le déploiement.

- Assurer une meilleure reproductibilité de l'environnement de développement.

## 6. Objectifs du projet

Les principaux objectifs de cette plateforme sont :

- Centraliser la gestion des projets informatiques.

- Améliorer la collaboration entre les développeurs.

- Faciliter la répartition et le suivi des tâches.

- Offrir une communication instantanée entre les membres.

- Visualiser l'avancement des projets.

- Simplifier la conception et la documentation technique.

- Faciliter l'intégration avec GitHub et les outils de développement.

---

**Projet :** Plateforme Collaborative de Gestion de Projets Informatiques  
**Architecture :** Microservices  
**Langage principal :** Java  
**Framework Backend :** Spring Boot

