# Fiche de test — API Covoiturage

Ce guide permet de vérifier l'API avec Postman, depuis le démarrage jusqu'aux parcours profils, véhicules, trajets, réservations, sécurité et journaux. Les requêtes d'écriture modifient la base de données : utilisez un environnement local de test, jamais une base de production.

## 1. Préparer l'environnement

### Prérequis

- Java 17 et Maven 3.9+ pour lancer les tests automatisés.
- Docker Compose pour démarrer PostgreSQL et, si souhaité, Elasticsearch, Logstash et Kibana.
- Postman pour les scénarios HTTP.

### Démarrer l'application

Depuis le dossier `covoiturage/` :

1. Si aucun fichier `.env` n'existe, copiez `.env.example` vers `.env` **sans écraser un fichier existant**.
2. Dans `.env`, configurez `JWT_SECRET` avec une clé aléatoire robuste et `POSTGRES_PASSWORD` avec le mot de passe adapté à la base locale.
3. Lancez les services :

```bash-
docker compose up --build -d
docker compose ps
```

Attendez que PostgreSQL et Elasticsearch soient sains et que l'API soit démarrée. L'API est normalement à `http://localhost:8080`, Swagger à `http://localhost:8080/swagger-ui.html`, Kibana à `http://localhost:5601` et Elasticsearch à `http://localhost:9200`.

Si vous exécutez les tests automatisés, ils n'ont pas besoin de Docker :

```bash
mvn test
mvn -Dtest=SecurityIntegrationTest test
```

Les tests d'intégration utilisent H2 et des données créées pour les tests ; ils ne valident pas à eux seuls les communications HTTP avec les conteneurs.

### Démarrage avec une base Docker déjà existante

Le volume PostgreSQL conserve les identifiants utilisés lors de sa création. Si l'API ne se connecte pas, vérifiez `docker compose logs postgres` et configurez `POSTGRES_USER` / `POSTGRES_PASSWORD` avec les identifiants de **ce volume**. Modifier les valeurs du `.env` ne change pas le mot de passe enregistré dans un volume déjà initialisé. Ne lancez pas `docker compose down -v` pour résoudre ce problème : cette commande supprime les données.

Si le port `8080` est déjà occupé, ne tuez pas un autre serveur à l'aveugle. Après avoir configuré les accès à PostgreSQL dans `.env`, vous pouvez exposer l'API sur `18080` sans remplacer les autres services Compose :

```bash
docker compose build api
docker compose run --detach --rm --name covoiturage-api-test \
  --publish 127.0.0.1:18080:8080 --no-deps api
```

Dans ce cas, utilisez `http://localhost:18080` comme `base_url` Postman. Pour arrêter cette instance de test :

```bash
docker stop covoiturage-api-test
```

## 2. Préparer Postman

1. Importez `postman-security-collection.json` et `postman-security-environment.json` depuis la racine du projet.
2. Sélectionnez l'environnement **Covoiturage - sécurité locale**.
3. Vérifiez `base_url` : `http://localhost:8080` (ou `http://localhost:18080` si vous utilisez le port alternatif).
4. Pour une base où les données d'exemple ont été initialisées, les comptes fournis sont `salma.fassi@email.com` et `hamid.alami@email.com`, avec le mot de passe de démonstration `password123`.
5. Pour les parcours métier, créez de préférence des comptes de test dédiés et utilisez les identifiants retournés par l'API. Gardez des variables séparées : `passenger_access_token`, `other_passenger_access_token`, `driver_access_token`, `other_driver_access_token`, `vehicle_id`, `trip_id` et `reservation_id`.

Dans les requêtes protégées, envoyez `Authorization: Bearer <accessToken>`. Un **access token** autorise les appels API ; un **refresh token** sert uniquement aux routes `/api/auth/refresh` et `/api/auth/logout`.

La collection fournie vérifie le cycle JWT et quelques erreurs d'autorisation, mais elle ne couvre pas les workflows complets décrits dans les sections suivantes. Ses identifiants par défaut (`1`, `2`) sont propres aux données d'exemple et doivent être remplacés si la base diffère.

## 3. Authentification et sécurité

Exécutez ces cas dans l'ordre et conservez les tokens de chaque compte dans des variables différentes.

| Cas | Requête | Résultat attendu |
| --- | --- | --- |
| Inscrire un passager | `POST /api/auth/register/passager` | `201`, `utilisateurId`, `profilId`, rôle `PASSAGER`; aucun mot de passe renvoyé. |
| Inscrire un conducteur | `POST /api/auth/register/conducteur` | `201`, profil conducteur créé. |
| Inscrire de nouveau la même adresse e-mail ou le même numéro de permis | Même route avec une valeur déjà utilisée | `409`. |
| Inscription avec champ obligatoire manquant, e-mail invalide ou mot de passe trop court | Route d'inscription | `400`. |
| Connexion avec identifiants valides | `POST /api/auth/login` | `200`, `accessToken`, `refreshToken`, `tokenType: Bearer`, rôle et `expiresIn`. |
| Connexion avec mot de passe erroné ou compte inconnu | `POST /api/auth/login` | `401`. |
| Appel protégé avec access token | `GET /api/passagers` | `200`. |
| Appel protégé sans token, avec token altéré ou avec refresh token | `GET /api/passagers` | `401`. |
| Renouvellement | `POST /api/auth/refresh` avec le refresh token courant | `200`, nouveaux tokens ; le refresh token reçu est différent de l'ancien. |
| Réutilisation de l'ancien refresh token | Même route avec l'ancien token | `401`. |
| Déconnexion | `POST /api/auth/logout` avec le refresh token courant | `204`, sans corps. |
| Renouvellement après déconnexion | `POST /api/auth/refresh` avec le token révoqué | `401`. |

Exemple d'inscription passager :

```http
POST {{base_url}}/api/auth/register/passager
Content-Type: application/json
```

```json
{
  "nom": "Test",
  "prenom": "Passager",
  "email": "passager.test.unique@example.test",
  "motDePasse": "TestPassword123!",
  "telephone": "0600000001"
}
```

Pour un conducteur, utilisez `/api/auth/register/conducteur` et ajoutez `"numeroPermis": "TEST-PERMIS-UNIQUE"`. Choisissez de nouvelles valeurs uniques si vous relancez le scénario.

L'inscription crée déjà le profil et renvoie `profilId` ; elle ne renvoie pas de tokens. Connectez-vous ensuite avec `POST /api/auth/login`. Pour enregistrer automatiquement le token de rôle dans **Tests** de la requête de login Postman :

```javascript
const body = pm.response.json();
pm.environment.set("access_token", body.accessToken);
pm.environment.set("refresh_token", body.refreshToken);
const tokenVariable = body.role === "CONDUCTEUR"
  ? "driver_access_token"
  : "passenger_access_token";
pm.environment.set(tokenVariable, body.accessToken);
```

Répétez avec des identifiants distincts pour le deuxième passager et le deuxième conducteur, et enregistrez leurs tokens dans `other_passenger_access_token` et `other_driver_access_token`. Utilisez `profilId` comme `driver_profile_id` ou `passenger_profile_id` dans les tests de lecture.

L'environnement Postman importe `expired_access_token` vide : tant qu'il n'est pas remplacé par un véritable JWT expiré, cette requête ne démontre pas l'expiration. Pour tester une expiration réelle, attendez l'expiration d'un access token ou réduisez temporairement sa durée de vie dans un environnement isolé.

## 4. Profils

Utilisez un access token valide. La lecture des profils est réservée aux utilisateurs authentifiés ; la modification est limitée au rôle et au profil courant.

| Action | Requête | Vérification |
| --- | --- | --- |
| Lister les conducteurs | `GET /api/conducteurs` | `200`. |
| Lire un conducteur | `GET /api/conducteurs/{{driver_profile_id}}` | `200`, ou `404` pour un identifiant inexistant. |
| Rechercher un conducteur | `GET /api/conducteurs/recherche?query=Test` | `200` et liste de correspondances. |
| Modifier son profil conducteur | `PUT /api/conducteurs/me` | `200`; un passager doit obtenir `403`. |
| Lister/lire/rechercher les passagers | `GET /api/passagers`, `GET /api/passagers/{id}`, `GET /api/passagers/recherche?email=...` | `200`; un identifiant inexistant renvoie `404`. |
| Modifier son profil passager | `PUT /api/passagers/me` | `200`; un conducteur doit obtenir `403`. |

Exemple de corps pour `PUT /api/passagers/me` :

```json
{
  "nom": "Test",
  "prenom": "Passager Modifie",
  "email": "passager.test.unique@example.test",
  "telephone": "0600000002"
}
```

Pour un profil conducteur, ajoutez `"numeroPermis": "TEST-PERMIS-UNIQUE"`. Après la modification, relisez le profil pour confirmer la persistance.

## 5. Véhicules

Connectez-vous comme conducteur. Enregistrez l'identifiant reçu à la création dans `vehicle_id`.

| Action | Requête | Résultat attendu |
| --- | --- | --- |
| Créer | `POST /api/vehicules` | `201`. |
| Lister ses véhicules | `GET /api/conducteurs/me/vehicules` | `200`, véhicule créé présent. |
| Lire/modifier | `GET /api/vehicules/{{vehicle_id}}`, `PUT /api/vehicules/{{vehicle_id}}` | `200`, uniquement pour son propriétaire. Relisez après `PUT`. |
| Supprimer un véhicule inutilisé | `DELETE /api/vehicules/{{vehicle_id}}` | `204`; un `GET` suivant renvoie `404`. |
| Accéder aux véhicules comme passager ou modifier celui d'un autre conducteur | Routes véhicule | `403`. |
| Créer une immatriculation déjà utilisée ou supprimer un véhicule lié à un trajet | Routes véhicule | `409`. |
| Envoyer des champs obligatoires invalides ou une capacité hors de 1 à 8 | `POST` ou `PUT /api/vehicules` | `400`. |

Exemple de corps :

```json
{
  "marque": "Toyota",
  "modele": "Corolla",
  "immatriculation": "TEST-UNIQUE-001",
  "couleur": "Bleu",
  "capacite": 3
}
```

Gardez un deuxième véhicule inutilisé pour tester la suppression réussie ; le véhicule d'un trajet ne peut pas être supprimé.

## 6. Trajets

Créez un trajet avec le véhicule du conducteur authentifié et une heure de départ dans le futur. Les tarifs sont cumulés depuis le départ : le premier prix doit être `0`, puis les heures et les prix doivent augmenter. Les villes doivent être distinctes et les ordres consécutifs, en commençant par `0`.

Avant la création, ajoutez ce script dans **Pre-request Script** de la requête Postman de publication. Il définit les trois horaires à partir de l'heure courante (départ dans 72 heures), ce qui évite les dates d'exemple périmées :

```javascript
function localDateTime(date) {
  const pad = (value) => String(value).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
    + `T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

const start = new Date(Date.now() + 72 * 60 * 60 * 1000);
start.setSeconds(0, 0);
const middle = new Date(start.getTime() + 90 * 60 * 1000);
const end = new Date(start.getTime() + 4 * 60 * 60 * 1000);
pm.environment.set("trip_start", localDateTime(start));
pm.environment.set("trip_middle", localDateTime(middle));
pm.environment.set("trip_end", localDateTime(end));
pm.environment.set("trip_date", localDateTime(start).slice(0, 10));
```

Exemple de corps pour `POST /api/trajets` :

```json
{
  "vehiculeId": {{vehicle_id}},
  "placesPropose": 2,
  "pointsArret": [
    {"ville":"Rabat","ordre":0,"heureDePassage":"{{trip_start}}","prix":0},
    {"ville":"Casablanca","ordre":1,"heureDePassage":"{{trip_middle}}","prix":40},
    {"ville":"Marrakech","ordre":2,"heureDePassage":"{{trip_end}}","prix":120}
  ]
}
```

Parcours nominal :

1. `POST /api/trajets` avec un token conducteur propriétaire → `201`; enregistrez l'identifiant en `trip_id`. La réponse doit indiquer `PUBLIE` et les places proposées disponibles.
2. `GET /api/trajets/{{trip_id}}` → `200`; vérifiez l'ordre des arrêts, le conducteur, le véhicule et les places restantes.
3. Recherchez un segment avec `GET /api/trajets/recherche?villeDepart=Rabat&villeArrivee=Marrakech&date={{trip_date}}&nbPlaces=1&page=0&size=10`. Essayez aussi un segment intermédiaire, `prixMax`, une page vide et un itinéraire sans résultat.
4. `GET /api/trajets/{{trip_id}}/reservations` → `200` pour le conducteur propriétaire ; `403` pour un autre conducteur ou un passager.
5. `PATCH /api/trajets/{{trip_id}}/annuler` par le propriétaire → `200`, statut `ANNULE`; vérifiez aussi les réservations associées. Un autre conducteur doit recevoir `403`.

Vérifiez également les refus : passager qui publie (`403`), conducteur utilisant le véhicule d'un autre (`403`), date passée, places au-delà de la capacité, moins de deux arrêts, villes répétées, ordre discontinu, heures/prix non croissants ou premier prix non nul (`400`). Pour `PATCH /api/trajets/{id}/terminer`, l'heure de départ doit déjà être passée ; avant cela, le résultat attendu est un conflit métier `409`.

## 7. Réservations

Créez un trajet neuf avec au moins deux places et trois arrêts (prix cumulés, par exemple `0`, `40`, `120`). Pour vérifier le doublon, l'épuisement des places et le refus d'une troisième réservation, préparez trois comptes passagers distincts.

Exemple de `POST /api/reservations` :

```json
{
  "trajetId": 1,
  "villeMontee": "Casablanca",
  "villeDescente": "Marrakech",
  "nbrPlaces": 1
}
```

Remplacez `trajetId` et les villes par des valeurs du trajet réellement créé. Vérifiez dans l'ordre :

1. Réservation avec un token passager → `201`, statut `CONFIRMEE`; enregistrez l'identifiant comme `reservation_id`.
2. Montant attendu : `(prix cumulé à la descente - prix cumulé à la montée) × nombre de places`. Dans l'exemple ci-dessus, Casablanca → Marrakech vaut `(120 - 40) × 1 = 80`.
3. `GET /api/reservations/me`, `GET /api/reservations/{{reservation_id}}` et `GET /api/passagers/me/reservations` → `200` et réservation visible pour son propriétaire.
4. Répétez la réservation avec le même passager sur le même trajet → `409` (réservation confirmée déjà existante).
5. Avec un second passager, réservez la dernière place. Le trajet doit passer à `COMPLET` avec zéro place restante. Avec le troisième passager (sans réservation confirmée sur ce trajet), essayez de réserver : la réponse doit être `409`, car le trajet est complet.
6. Annulez une réservation plus de 24 heures avant le départ avec `PATCH /api/reservations/{{reservation_id}}/annuler` → `200`, statut `ANNULEE`; le trajet doit repasser à `PUBLIE` et la place être disponible.
7. Annuler à nouveau la même réservation ou annuler dans les 24 heures du départ → `409`. Un autre passager qui lit ou annule cette réservation doit recevoir `403`.

Utilisez un trajet distinct avec un départ futur dans moins de 24 heures pour vérifier le délai d'annulation. Un conducteur ne peut pas créer ou consulter une réservation passager (`403`). Des villes absentes du trajet ou une montée située après la descente donnent `400`; un trajet inconnu donne `404`; un trajet annulé/complet ou un nombre de places insuffisant donne `409`.

Pour tester l'annulation en cascade, créez une autre réservation confirmée puis faites annuler le trajet par son conducteur : la réservation doit passer à `ANNULEE`. N'utilisez pas le même objet pour tous les scénarios : les opérations changent l'état des données.

## 8. Vérifier les réponses d'erreur

Pour des erreurs `400`, `401`, `403`, `404` et `409`, vérifiez le statut HTTP et le format JSON commun :

```json
{
  "timestamp": "...",
  "code": 403,
  "type": "ACCESS_DENIED",
  "message": "...",
  "chemin": "/api/vehicules/12"
}
```

`code` doit correspondre au statut HTTP et `chemin` à la route appelée. Après chaque création ou modification réussie, faites une requête `GET` pour vérifier que l'état a bien été enregistré.

## 9. Journaux Elasticsearch et Kibana

Avec l'API lancée par Compose, générez au moins une connexion réussie/échouée, une requête protégée, un `401`, un `403`, une publication de trajet et une création/annulation de réservation.

1. Vérifiez qu'un index existe : `GET http://localhost:9200/_cat/indices/covoiturage-*?v`.
2. Ouvrez Kibana à `http://localhost:5601`, créez si nécessaire une vue de données `covoiturage-*` avec `@timestamp`, puis utilisez **Discover**.
3. Recherchez les événements HTTP `401` et `403`, puis un identifiant métier connu (`business_id`, `trip_id` ou identifiant de réservation).
4. Vérifiez les champs d'audit comme `@timestamp`, `level`, `environment`, `user_id`, `role`, `endpoint`, `http_method`, `http_status` et `duration_ms`; les événements métier doivent contenir leur identifiant.
5. Vérifiez qu'aucun mot de passe, access token, refresh token ou secret n'est présent dans les messages ou champs indexés.

## 10. Checklist de fin

- [ ] Inscription, login, refresh avec rotation, logout et refus des tokens invalides testés.
- [ ] Profils et véhicules créés/consultés/modifiés ; propriété et rôles vérifiés.
- [ ] Trajet créé, recherché sur un segment, consulté et annulé ; validations vérifiées.
- [ ] Réservation et calcul du prix vérifiés ; places, statuts, annulation et cas de conflit testés.
- [ ] Les statuts `400`, `401`, `403`, `404` et `409` et leur corps JSON sont conformes.
- [ ] Les événements apparaissent dans Kibana sans donnée sensible.
- [ ] `mvn test` passe.

## Dépannage rapide

| Symptôme | Vérification / solution |
| --- | --- |
| API non joignable | `docker compose ps`, puis `docker compose logs api`; vérifiez que l'URL Postman utilise le port réellement exposé. |
| `8080` déjà utilisé | Utilisez le démarrage alternatif sur `18080` ci-dessus et modifiez `base_url` dans Postman. |
| PostgreSQL affiche `role "postgres" does not exist` ou refuse le mot de passe | Le volume a été initialisé avec d'autres identifiants : retrouvez les valeurs d'origine et configurez `POSTGRES_USER` / `POSTGRES_PASSWORD` en conséquence. Ne supprimez pas le volume pour contourner le problème. |
| Login de démonstration refusé | Vérifiez que `data.sql` a été exécuté et que la base contient les utilisateurs d'exemple ; sinon inscrivez un compte de test dédié. |
| `401` pour un endpoint métier | Renouvelez le login et vérifiez le Bearer **access token**, pas le refresh token. |
| `403` inattendu | Vérifiez le rôle du token ainsi que le propriétaire de la ressource et du véhicule. |
| ID Postman introuvable | Les ID préremplis correspondent aux données d'exemple ; utilisez ceux retournés par vos propres créations. |