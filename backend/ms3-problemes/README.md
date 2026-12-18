# MS3 — Problèmes

MS3 gère les énoncés et les cas de test. Il utilise PostgreSQL, appelle MS2 par OpenFeign via Eureka et fournit à MS5 les données nécessaires à l’évaluation. Le port par défaut est **8083** et Swagger est disponible sur [localhost:8083/swagger-ui.html](http://localhost:8083/swagger-ui.html).

## Démarrage et tests

Depuis la racine du projet :

```bash
docker compose -f infrastructure/docker-compose.yml --profile services up -d --build probleme-service hackathon-service rabbitmq keycloak
docker build --target tests backend/ms3-problemes
```

La cible Docker `tests` exécute Maven avec H2 et des dépendances simulées. On peut aussi lancer la suite avec `mvn -f backend/ms3-problemes/pom.xml test` sous Java 17.

## API

| Requête | Fonction | Accès |
|---|---|---|
| `GET /api/problemes`, `GET /api/problemes/{id}`, `GET /api/problemes/hackathon/{id}` | Lire les énoncés | Public |
| `POST /api/problemes`, `PUT /api/problemes/{id}`, `DELETE /api/problemes/{id}` | CRUD des problèmes | Admin ou organisateur du hackathon |
| `GET /api/problemes/{id}/exemples` | Lire les cas visibles | Public |
| `GET /api/problemes/{id}/cas-tests`, `GET /api/problemes/cas-tests/{id}` | Lire les cas complets, y compris les cas cachés | MS5, admin ou organisateur du hackathon |
| `POST /api/problemes/{id}/cas-tests`, `PUT /api/problemes/cas-tests/{id}`, `DELETE /api/problemes/cas-tests/{id}` | CRUD des cas de test | Admin ou organisateur du hackathon |

Exemple de problème, en remplaçant `7` par l’identifiant d’un hackathon dans MS2 :

```json
{
  "titre": "Somme",
  "description": "Lire deux nombres et afficher leur somme",
  "difficulte": "FACILE",
  "points": 100,
  "limiteTemps": 2000,
  "limiteMemoire": 256,
  "hackathonId": 7
}
```

Pour un cas de test, envoyer `{"entree":"2 3","sortieAttendue":"5","visible":false,"poids":3}`. Le poids par défaut vaut 1. MS5 reçoit les limites en millisecondes et en mégaoctets avec chaque cas. Si MS2 ne trouve pas le hackathon, MS3 renvoie **404**. Si MS2 est indisponible, MS3 renvoie **503**.

## Keycloak et accès MS5

Les jetons doivent avoir l’audience `probleme-service`. Dans le realm `challengehub`, les rôles du realm sont `ADMIN`, `ORGANISATEUR` et `MS5`. Pour un organisateur, ajouter au jeton le claim `userId` égal à l’identifiant `organisateurId` de MS2. Swagger accepte le jeton via **Authorize**.

Pour l’appel de MS5, configurer un client confidentiel `execution-feign` avec comptes de service dans Keycloak. Donner à son compte le rôle `MS5` et ajouter le mapper d’audience `probleme-service` au jeton d’accès. Dans `infrastructure/.env`, configurer le profil `MS5_FEIGN_PROFILE=ms3-keycloak`, le secret client `MS5_MS3_CLIENT_SECRET` et un secret interne distinct `MS5_FEIGN_INTERNAL_TOKEN`, partagé entre FastAPI et son composant Feign par Compose. L’URL publique Keycloak de Compose fixe l’issuer. Si tu changes cette URL, fais correspondre `MS3_KEYCLOAK_ISSUER` à l’issuer du realm. Le composant Feign récupère son jeton via l’adresse interne Keycloak. Pour FastAPI seul, `MS3_ACCESS_TOKEN` accepte un jeton de service valide.

## RabbitMQ et retry

La création, la modification et la suppression d’un problème enregistrent un événement dans PostgreSQL, dans la même transaction que le CRUD. Le planificateur publie sur l’exchange `challengehub.problems`. La file durable `problemes.events` reçoit les clés `problem.created`, `problem.updated` et `problem.deleted`.

Le message contient `eventId`, `type`, `problemeId`, `hackathonId` et `occurredAt`. Une publication confirmée et routée est retirée de la table `probleme_outbox`. En cas de panne, MS3 conserve l’événement et retente avec un délai croissant. Les consommateurs peuvent dédupliquer les nouvelles livraisons par `eventId`.
