# Covoiturage API — Plateforme Backend Multi-Étapes

API RESTful développée avec **Java 17** et **Spring Boot 4** pour gérer une plateforme de covoiturage interurbain, sécurisée par JWT, avec itinéraires multi-étapes, réservations, tests d'intégration et centralisation des journaux.

---

## Table des matières

- [Fonctionnalités principales](#-fonctionnalités-principales)
- [Stack technique](#-stack-technique)
- [Architecture du projet](#-architecture-du-projet)
- [Prérequis](#-prérequis)
- [Installation et démarrage](#-installation-et-démarrage)
- [Documentation API (Swagger)](#-documentation-api-swagger)
- [Endpoints principaux et authentification](#-endpoints-principaux-et-authentification)
- [Règles métier implémentées](#-règles-métier-implémentées)
- [Tests](#-tests)
- [Fiche complète de test Postman](docs/guide-de-test.md)
- [Sécurité JWT, autorisations, Postman et observabilité](docs/security-observability.md)

---

## Fonctionnalités principales

- **Gestion des utilisateurs :** Inscription, consultation et mise à jour des profils **Conducteurs** (avec numéro de permis unique) et **Passagers**.
- **Gestion de la flotte de véhicules :** Ajout, modification, consultation et suppression sécurisée des véhicules d'un conducteur (blocage si lié à un trajet).
- **Publication de trajets multi-étapes :** Création d'itinéraires composés d'une liste ordonnée de points d'arrêt avec validation stricte des horaires et tarifs cumulatifs.
- **Recherche segmentée & paginée :** Recherche de trajets disponibles entre deux étapes quelconques du parcours (montée avant descente), filtrée par date, nombre de places et prix maximal du segment.
- **Gestion des réservations :** Réservation de places sur un segment donné, calcul automatique du montant total, bascule automatique du statut du trajet (`PUBLIE` $\leftrightarrow$ `COMPLET`) et annulation sous condition de délai (24h).
- **Cycle de vie des trajets :** Clôture d'un trajet après l'heure de départ (`TERMINE`) ou annulation (`ANNULE`) entraînant l'annulation automatique en cascade des réservations confirmées.

---

## Stack technique

| Catégorie | Technologies |
| :--- | :--- |
| **Langage & Core** | Java 17 (Records, Stream API, Java Time API) |
| **Framework Backend** | Spring Boot 4.1.2, Spring Web MVC, Bean Validation |
| **Persistance & ORM** | Spring Data JPA, Hibernate, requêtes JPQL optimisées (`JOIN FETCH`) |
| **Base de données** | PostgreSQL 17 |
| **Sécurité** | Spring Security stateless, JWT access/refresh, BCrypt |
| **Observabilité** | Logback JSON, Logstash, Elasticsearch et Kibana |
| **Conteneurisation** | Docker & Docker Compose |
| **Mapping & Productivité** | MapStruct 1.6.3, Lombok, SLF4J |
| **Documentation API** | Springdoc OpenAPI 3 (Swagger UI) |
| **Tests & Qualité** | JUnit 5, Mockito, AssertJ, MockMvc, H2 |
| **Build & Versioning** | Maven, Git & GitHub (`main`, `dev`) |

---

## Architecture du projet

Le projet suit une **architecture en couches** stricte avec séparation des responsabilités :

```text
src/main/java/com/covoiturage/covoiturage_api/
├── controller/       # Exposition des endpoints REST & validation @Valid
├── service/          # Interfaces des services métier
│   └── impl/         # Implémentation des règles de gestion & transactions
├── repository/       # Accès aux données Spring Data JPA & requêtes JPQL
├── entity/           # Entités JPA (Conducteur, Passager, Vehicule, Trajet, PointArret, Reservation)
├── enums/            # Énumérations (StatutTrajet, StatutReservation)
├── dto/              # Java Records pour les requêtes (request) et réponses (response)
├── mapper/           # Interfaces MapStruct pour la conversion Entité <-> DTO
├── security/         # Filtre JWT et règles d'ownership
└── exception/        # Erreurs JSON normalisées (timestamp, code, type, message, chemin)
```

---

## Prérequis

- **Java JDK 17** ou supérieur
- **Maven 3.9+**
- **Docker** et **Docker Compose** (PostgreSQL et stack Elasticsearch/Kibana)
- Environ **4 Go de mémoire disponible** pour démarrer Elasticsearch et Kibana localement

---

## Installation et démarrage

### 1. Cloner le dépôt
```bash
git clone https://github.com/<votre-utilisateur>/covoiturage-api.git
cd covoiturage-api
```

### Démarrage recommandé : stack complète

À la racine du projet, créez un fichier `.env` local à partir de l'exemple, puis remplacez `JWT_SECRET` par une clé générée (ne réutilisez jamais la valeur d'exemple en production) :
```bash
cp .env.example .env
openssl rand -base64 32
# Copier le résultat dans JWT_SECRET dans .env
docker compose up --build -d
docker compose ps
```

Services exposés uniquement sur la machine locale : API `http://localhost:8080`, PostgreSQL `localhost:5433`, Adminer `http://localhost:8081`, Kibana `http://localhost:5601` et Elasticsearch `http://localhost:9200`. Elasticsearch et Kibana sont configurés sans authentification pour le développement local : ne les exposez pas sur un réseau public.

Si une ancienne stack tourne déjà, `docker compose up --build -d` recrée les services dont la configuration a changé et conserve les volumes nommés. Le mot de passe PostgreSQL est conservé dans le volume existant : mettez `POSTGRES_PASSWORD` dans `.env` à la valeur déjà configurée en base avant de redémarrer. Ne lancez pas `docker compose down -v` sauf si vous souhaitez supprimer les données.

### Démarrage direct de l'API

Lancez PostgreSQL et Elasticsearch/Logstash/Kibana séparément ou via Compose. Le shell Maven ne charge pas automatiquement `.env` : exportez les variables nécessaires, par exemple :
```bash
set -a
. ./.env
set +a
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5433/covoiturage_db
export SPRING_DATASOURCE_PASSWORD="$POSTGRES_PASSWORD"
mvn spring-boot:run
```
Pour lancer uniquement l'API sans Elasticsearch, ne définissez pas `SPRING_PROFILES_ACTIVE=docker`. L'API démarre sur `http://localhost:8080`.

---

## Documentation API (Swagger)

Une fois l'application démarrée, l'interface interactive **Swagger UI** est accessible à l'adresse :
- **Swagger UI :** `http://localhost:8080/swagger-ui.html`
- **Spécification OpenAPI JSON :** `http://localhost:8080/v3/api-docs`

---

## Endpoints principaux et authentification

Seuls `/api/auth/**`, Swagger et OpenAPI sont publics. Toute autre route `/api/**` requiert `Authorization: Bearer <accessToken>`. Le détail des routes, rôles, règles de propriété, exemples JWT, collection Postman et observabilité est dans [la documentation sécurité/observabilité](docs/security-observability.md).

| Méthode | Endpoint | Accès |
| :--- | :--- | :--- |
| `POST` | `/api/auth/register/conducteur` | Public |
| `POST` | `/api/auth/register/passager` | Public |
| `POST` | `/api/auth/login` | Public ; renvoie access et refresh tokens |
| `POST` | `/api/auth/refresh` | Public ; rotation du refresh token |
| `POST` | `/api/auth/logout` | Public ; révoque le refresh token fourni |
| `GET/PUT` | `/api/conducteurs`, `/api/passagers`, `.../me` | Lecture pour utilisateur authentifié ; modification par rôle et profil courant |
| `POST/GET/PUT/DELETE` | `/api/vehicules[/{id}]` | Conducteur propriétaire uniquement |
| `POST/GET/PATCH` | `/api/trajets[/{id}]` | Publication, fin et annulation par le conducteur propriétaire ; recherche/détail authentifiés |
| `POST/GET/PATCH` | `/api/reservations[/{id}]` | Passager ; seules ses réservations sont consultables/annulables |

---

## Règles métier implémentées

1. **Intégrité des parcours :**
   - Minimum 2 points d'arrêt séquentiels (`0, 1, 2...`).
   - Villes uniques sur le trajet, départ dans le futur, heures de passage et prix cumulatifs strictement croissants (prix initial = `0.00`).
   - Le conducteur doit être propriétaire du véhicule et les places proposées doivent être comprises entre `1` et la capacité du véhicule.
2. **Calculs dynamiques :**
   - **Places restantes :** $\text{Places proposées} - \sum \text{Places des réservations CONFIRMEE}$ (jamais stockées en base).
   - **Montant réservation :** $(\text{Prix}_{\text{descente}} - \text{Prix}_{\text{montée}}) \times \text{Nombre de places}$.
3. **Gestion automatique des statuts :**
   - Le trajet passe automatiquement à `COMPLET` lorsque `placesRestantes == 0`, et repasse à `PUBLIE` si une annulation libère des places.
   - Un passager ne peut posséder qu'une seule réservation `CONFIRMEE` par trajet et peut annuler jusqu'à **24 heures avant le départ**.
   - L'annulation d'un trajet bascule toutes ses réservations `CONFIRMEE` vers `ANNULEE` dans la même transaction.
4. **Gestion des erreurs normalisée :** les erreurs JSON exposent `timestamp`, `code`, `type`, `message` et `chemin`. `401` indique une authentification absente/invalide, `403` un refus de rôle/propriété, `409` une règle métier ou une contrainte d'unicité.

---

## Tests

La suite comprend des tests unitaires de services et des tests d'intégration de sécurité avec `@SpringBootTest`, `MockMvc` et une base H2 éphémère. Aucun conteneur externe n'est nécessaire pour lancer les tests.

Lancer toute la suite ou seulement les scénarios de sécurité :
```bash
mvn test
mvn -Dtest=SecurityIntegrationTest test
```

Les comptes et trajets de démonstration sont insérés par `data.sql` au démarrage PostgreSQL. Le mot de passe de démonstration indiqué dans le script SQL ne doit jamais être utilisé pour un compte réel.

Pour un parcours manuel complet dans Postman — démarrage, comptes, profils, véhicules, trajets, réservations, sécurité et Kibana — suivre la [fiche complète de test](docs/guide-de-test.md).
![CI Status](https://github.com/rachadelrhilani/covoiturage/actions/workflows/ci.yml/badge.svg)