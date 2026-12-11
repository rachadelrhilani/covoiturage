# Sécurité JWT, autorisations et observabilité

## Authentification et flux des jetons

L'API n'utilise pas de session HTTP. Les routes `/api/auth/**` sont publiques ; les autres routes `/api/**` nécessitent un access token transmis dans `Authorization: Bearer <accessToken>`. L'access token a une durée de vie de 15 minutes par défaut. Le refresh token expire après 7 jours, n'est accepté que par `/api/auth/refresh` et est révoqué par `/api/auth/logout`.

Un JWT est composé de trois blocs Base64URL séparés par des points :

- **Header** : type `JWT` et algorithme de signature `HS256`.
- **Payload** : sujet (`sub`, l'email), rôle, dates d'émission (`iat`) et d'expiration (`exp`). Ne mettez aucune information secrète dans ce payload : un JWT signé n'est pas chiffré.
- **Signature** : calculée à partir du header, du payload et de `JWT_SECRET`; elle permet de détecter toute modification.

Le refresh token est aléatoire et opaque. Seul son empreinte SHA-256 est stockée en base. Une rotation verrouille l'enregistrement en base, révoque l'ancien jeton et crée un nouveau refresh token avec un nouvel access token. Le logout révoque le refresh token et répond `204`; les refresh tokens inconnus, expirés ou révoqués ne peuvent pas être renouvelés.

```mermaid
sequenceDiagram
    participant C as Client
    participant A as API
    participant F as JwtAuthenticationFilter
    participant DB as Base de données
    C->>A: POST /api/auth/login (email, motDePasse)
    A->>DB: Vérifie le mot de passe BCrypt et le compte
    A-->>C: accessToken + refreshToken
    C->>A: GET /api/passagers/me/reservations (Bearer accessToken)
    A->>F: Valide signature et expiration, charge l'utilisateur actif
    F-->>A: Authentication + rôle
    A-->>C: Réponse protégée (ou 401/403)
    C->>A: POST /api/auth/refresh (refreshToken)
    A->>DB: Vérifie, verrouille, révoque l'ancien et enregistre le nouveau hash
    A-->>C: Nouvel accessToken + nouveau refreshToken
    C->>A: POST /api/auth/logout (refreshToken courant)
    A->>DB: Révoque le refresh token
    A-->>C: 204 No Content
```

### Exemples HTTP

Connexion (les comptes ci-dessous sont des comptes de démonstration créés par `data.sql`) :

```http
POST /api/auth/login
Content-Type: application/json

{"email":"salma.fassi@email.com","motDePasse":"password123"}
```

Utilisation de l'access token :

```http
GET /api/passagers/me/reservations
Authorization: Bearer <accessToken>
```

Renouvellement et logout :

```http
POST /api/auth/refresh
Content-Type: application/json

{"refreshToken":"<refreshToken courant>"}
```

```http
POST /api/auth/logout
Content-Type: application/json

{"refreshToken":"<refreshToken courant>"}
```

La valeur `expiresIn` de la réponse de login est exprimée en secondes. Les durées sont configurables avec `JWT_ACCESS_EXPIRATION` et `JWT_REFRESH_EXPIRATION` (millisecondes). `JWT_SECRET` doit rester hors du dépôt et être une clé aléatoire robuste ; la valeur dans `.env.example` est réservée au développement.

### Pourquoi JWT plutôt que Basic Auth ?

Basic Auth renvoie les identifiants à chaque requête (encodés, mais pas chiffrés sans TLS). Ici, le mot de passe n'est envoyé qu'au login et vérifié avec BCrypt ; les requêtes suivantes utilisent un access token signé, de courte durée et sans état de session serveur. Le refresh token permet de renouveler l'access token sans conserver de mot de passe côté client. Le serveur conserve uniquement l'état nécessaire à la révocation/rotation des refresh tokens.

### Filtre JWT dans Spring Security

`SecurityConfig` configure `SessionCreationPolicy.STATELESS`, désactive CSRF pour cette API bearer et ajoute `JwtAuthenticationFilter` avant le filtre d'authentification username/password. Le filtre extrait le Bearer token, vérifie signature/expiration, charge l'utilisateur depuis la base (un compte désactivé n'est pas authentifié), puis peuple le `SecurityContext`. `@PreAuthorize` contrôle le rôle dans les contrôleurs ; les services comparent ensuite le propriétaire de la ressource à l'utilisateur authentifié. L'authentification (401) est ainsi séparée de l'autorisation (403).

## Autorisations et ownership

Toutes les routes ci-dessous, sauf `/api/auth/**`, Swagger et OpenAPI, exigent d'abord un access token valide.

| Domaine | Conducteur | Passager |
| --- | --- | --- |
| Profils | Lire les profils/listes/recherche ; modifier son profil via `PUT /api/conducteurs/me` | Lire les profils/listes/recherche ; modifier son profil via `PUT /api/passagers/me` |
| Véhicules | Créer, lire, modifier et supprimer uniquement ses véhicules | Aucun accès aux routes véhicules |
| Trajets | Publier et gérer uniquement ses trajets ; consulter leurs réservations | Rechercher et consulter les trajets |
| Réservations | Consulter les réservations de ses trajets | Créer, consulter et annuler uniquement ses réservations |

### Routes publiques

| Méthode | Route | Résultat |
| --- | --- | --- |
| `POST` | `/api/auth/register/conducteur` | Crée un compte conducteur (`201`) |
| `POST` | `/api/auth/register/passager` | Crée un compte passager (`201`) |
| `POST` | `/api/auth/login` | Vérifie email/mot de passe et renvoie les deux tokens (`200`) |
| `POST` | `/api/auth/refresh` | Effectue une rotation et renvoie les deux nouveaux tokens (`200`) |
| `POST` | `/api/auth/logout` | Révoque le refresh token (`204`) |

### Routes protégées principales

| Méthode | Route | Rôle et propriété |
| --- | --- | --- |
| `GET` | `/api/conducteurs`, `/api/conducteurs/{id}`, `/api/conducteurs/recherche?query=...` | Tout utilisateur authentifié (lecture) |
| `PUT` | `/api/conducteurs/me` | Conducteur authentifié, son profil |
| `GET` | `/api/passagers`, `/api/passagers/{id}`, `/api/passagers/recherche?email=...` | Tout utilisateur authentifié (lecture) |
| `PUT` | `/api/passagers/me` | Passager authentifié, son profil |
| `POST` | `/api/vehicules` | Conducteur ; crée pour son compte |
| `GET`, `PUT`, `DELETE` | `/api/vehicules/{id}` | Conducteur propriétaire seulement |
| `GET` | `/api/conducteurs/me/vehicules` | Conducteur authentifié, ses véhicules |
| `POST` | `/api/trajets` | Conducteur ; le véhicule doit lui appartenir |
| `GET` | `/api/trajets/recherche?...`, `/api/trajets/{id}` | Tout utilisateur authentifié |
| `GET` | `/api/trajets/{id}/reservations` | Conducteur propriétaire du trajet |
| `PATCH` | `/api/trajets/{id}/terminer`, `/api/trajets/{id}/annuler` | Conducteur propriétaire du trajet |
| `POST` | `/api/reservations` | Passager authentifié |
| `GET` | `/api/reservations/me`, `/api/reservations/{id}`, `/api/passagers/me/reservations` | Passager propriétaire |
| `PATCH` | `/api/reservations/{id}/annuler` | Passager propriétaire |

Les paramètres `conducteurId` ou `passagerId` fournis par le client ne servent pas à décider de la propriété : les services utilisent l'utilisateur authentifié. Les tentatives sur un autre utilisateur/ressource répondent `403`.

### Format des erreurs

Les erreurs REST utilisent le même JSON, y compris les refus émis par Spring Security :

```json
{
  "timestamp": "2026-12-10T12:00:00Z",
  "code": 403,
  "type": "ACCESS_DENIED",
  "message": "Vous n'êtes pas autorisé à effectuer cette action.",
  "chemin": "/api/vehicules/12"
}
```

`401` : token absent, invalide, expiré, révoqué (sur refresh) ou utilisateur désactivé. `403` : rôle interdit ou ressource appartenant à un autre utilisateur. Les erreurs de validation sont `400`; les conflits/règles métier sont `409`.

## Tests d'intégration de sécurité

Exécution sans Docker, PostgreSQL ni Elasticsearch :

```bash
mvn -Dtest=SecurityIntegrationTest test
```

La suite `@SpringBootTest` + `MockMvc` utilise H2, crée ses propres utilisateurs/ressources, puis vérifie :

1. Login valide avec les deux tokens et accès protégé valide.
2. Mauvais mot de passe (`401`).
3. Absence de token et access token expiré (`401`).
4. Rotation du refresh token et rejet de l'ancien (`401`).
5. Logout puis rejet du refresh token révoqué (`401`).
6. Access token d'un utilisateur désactivé (`401`).
7. Refresh token d'un compte désactivé refusé et révoqué définitivement (`401`).
8. Passager qui publie un trajet (`403`).
9. Conducteur qui réserve (`403`).
10. Passager qui lit la réservation d'un autre passager (`403`).
11. Conducteur qui modifie le véhicule d'un autre conducteur (`403`).
12. Accès véhicule passager/inter-conducteur refusé, accès du propriétaire permis.

La suite entière : `mvn test`.

## Collection Postman

Importer [`postman-security-collection.json`](../postman-security-collection.json) et [`postman-security-environment.json`](../postman-security-environment.json), puis choisir l'environnement `Covoiturage - sécurité locale`. Les requêtes de login définissent les variables de tokens. Les scénarios couvrent login valide/invalide, refresh et rotation, logout/révocation, protected route avec/sans token/avec token expiré, et refus 403 de rôle et de propriété. Les IDs `1` de l'environnement correspondent aux données de démonstration PostgreSQL ; créez/ajustez les ressources si la base a été modifiée.

## Elasticsearch et Kibana

En mode Compose, le profil Spring `docker` active l'encoder Logstash JSON dans `logback-spring.xml`. `RequestAuditFilter` journalise chaque requête avec les champs `@timestamp`, `level`, `environment`, `user_id`, `role`, `endpoint`, `http_method`, `http_status` et `duration_ms`. Les événements d'authentification n'incluent ni mot de passe ni token. Les événements métier ajoutent `business_type`, `business_id`, `trip_id` et un événement textuel `business_event` pour la création/annulation d'une réservation et la publication/fin/annulation d'un trajet.

Le flux est `API (TCP/JSON) -> Logstash (port interne 5000) -> Elasticsearch`, index quotidien `covoiturage-YYYY.MM.dd`; Kibana est sur `http://localhost:5601`.

1. Démarrez `docker compose up --build -d` et attendez que les conteneurs soient `healthy`/`running` (`docker compose ps`).
2. Faites un login ou une requête protégée ; vérifiez `http://localhost:9200/_cat/indices/covoiturage-*?v`.
3. Dans Kibana, ouvrez **Stack Management → Data Views → Create data view**, nommez-le `covoiturage-*`, sélectionnez `@timestamp` comme champ temporel, puis ouvrez **Discover**.
4. Recherchez les échecs HTTP avec `http_status: "401" or http_status: "403"`, une réservation par `business_type: "reservation" and business_id: "1"`, ou les créations/annulations dans `message` avec `message: *reservation_created*` / `message: *reservation_cancelled*`.
5. Pour les conflits, utilisez `http_status: "409"`, puis filtrez par `endpoint`, `trip_id` ou `business_id` lorsqu'ils sont présents dans l'événement métier.

Elasticsearch/Kibana de Compose désactivent la sécurité Elastic pour faciliter le développement local : leurs ports sont liés à `127.0.0.1`. N'utilisez pas cette configuration en production ; activez TLS/authentification, utilisez des secrets externes et restreignez le réseau. Les tokens ne sont jamais inclus dans les messages d'audit et la query string (où des données sensibles pourraient être fournies) n'est pas journalisée.

## Diagramme de classes

Le diagramme inclut `RefreshToken` et ses relations avec `Utilisateur` :

![Diagramme de classes UML](class-diagram.svg)

Source PlantUML : [`class-diagram.puml`](class-diagram.puml).