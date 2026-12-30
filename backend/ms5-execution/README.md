# MS5 — Exécution

Service FastAPI qui exécute le code soumis (Python ou Java) contre les tests d'un problème et calcule le pourcentage de réussite. Port **8085**, base MySQL `execution_db`, enregistré dans Eureka. Le code est récupéré depuis MS4 et les tests depuis MS3; Docker Engine est requis pour l'exécuter dans un runner isolé.

## Flux

1. Envoyer `{"soumissionId": "..."}` à `POST /api/executions/requests` pour demander à MS5 de publier le message RabbitMQ. Pour le flux HTTP direct, utiliser `POST /api/executions`. Dans ce dernier cas, le **202** suit la validation auprès de MS4.
2. En arrière-plan : lecture de la soumission (MS4) et des tests (MS3), exécution, enregistrement du résultat.
3. MS4 reçoit le statut `EXÉCUTÉE` (ou `ERREUR`), MS6 reçoit le score. Si MS6 est injoignable, `score_transmis` reste à `false` et une tâche planifiée renvoie le score.
4. Le participant lit le résultat avec `GET /api/executions/{soumissionId}`.

Le score est la somme des poids des tests réussis divisée par la somme de tous les poids, multipliée par 100. Chaque résultat et le score final sont persistés dans MySQL.

## Installation

Prérequis : Python 3.11, MySQL 8 et Docker Engine (l'exécuteur démarre un conteneur jetable par cas de test).

```bash
cd backend/ms5-execution
python3.11 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env        # puis adapter DATABASE_URL, MS3_URL, MS4_URL, MS6_URL
```

## Base de données

```bash
mysql -u root -p -e "CREATE DATABASE execution_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"
alembic upgrade head
```

Compose applique les migrations de MS5 au démarrage. La migration `0002` ajoute la note et la date de suppression logique ; `0003` ajoute l’outbox de notifications MS4/RabbitMQ.

Construire l'image de sandbox avant le lancement local :

```bash
docker build -t challengehub-ms5-runner:local runner
```

Le service nécessite l'accès au socket Docker (`/var/run/docker.sock` dans Compose) pour créer les conteneurs d'exécution. Le profil Compose `services` construit automatiquement l'image runner.

## Démarrage

```bash
uvicorn app.main:app --host 0.0.0.0 --port 8085 --reload
```

- Swagger : http://localhost:8085/docs
- Santé : http://localhost:8085/health
- Via la Gateway : http://localhost:8080/api/executions/health
- Test fonctionnel (DB + runners Python et Java) : http://localhost:8080/api/executions/test
- Évaluation avec les cas réels de MS3 : `POST /api/executions/evaluate/{probleme_id}` avec uniquement `code` et `langage`. La sortie des cas cachés est masquée. Cette route fonctionne sans MS4 et MS6.
- Évaluation locale sans MS3/MS4/MS6 : `POST http://localhost:8085/api/executions/evaluate`
- Historique filtrable et paginé : `GET http://localhost:8085/api/executions`
- Détail : `GET http://localhost:8085/api/executions/{soumissionId}`
- Modification de la note : `PATCH /api/executions/{soumissionId}` avec `{"note":"Vérifiée"}`. Passer `null` pour effacer la note.
- Suppression logique : `DELETE /api/executions/{soumissionId}`. Après un **204**, la ligne disparaît des lectures et classements de MS5. Les exécutions en erreur et celles dont le score a été transmis peuvent être supprimées. Un **409** indique qu’il faut attendre la fin du traitement ou de la transmission. Le score déjà envoyé à MS6 est conservé.
- Publication RabbitMQ : `POST /api/executions/requests` avec `{"soumissionId":"s1"}`. Le **202** confirme la publication ; consulter ensuite le résultat par son identifiant.
- Meilleures exécutions par problème : `GET http://localhost:8085/api/executions/meilleures?problemeId=...`
- Swagger Gateway : http://localhost:8080/swagger-ui.html (Execution Service / MS5)

Pour évaluer le moteur avant de démarrer les autres microservices, envoyer du code et ses tests directement :

```bash
curl -X POST http://localhost:8085/api/executions/evaluate \
  -H 'Content-Type: application/json' \
  -d '{
    "langage": "PYTHON",
    "code": "n = int(input()); print(n * 2)",
    "tests": [
      {"id": "test-1", "input": "4", "output": "8", "poids": 1},
      {"id": "test-2", "input": "0", "output": "0", "poids": 1}
    ]
  }'
```

Cette route renvoie le verdict global, le pourcentage, la durée et le statut/sortie de chaque cas. Elle utilise les mêmes runners Python/Java et limites que le flux normal, mais ne crée pas d'exécution en base et ne notifie aucun autre service.

## Configuration

Variables d'environnement (voir `.env.example`). Priorité : environnement > `.env` > Config Server (`CONFIG_SERVER_URL`, optionnel) > valeurs par défaut. Eureka se désactive avec `EUREKA_ENABLED=false`.

### OpenFeign et découverte Eureka

Le profil Compose `services` lance `execution-feign`, le composant Spring de MS5. FastAPI lui transmet ses appels sortants via `FEIGN_URL`. Ses clients `@FeignClient` résolvent `probleme-service`, `soumission-service` et `classement-service` dans Eureka. Le port du composant Java reste interne au réseau Compose. Les délais et tentatives sur les erreurs transitoires restent gérés par MS5.

Avec `FEIGN_URL` vide, le lancement Python seul utilise les URL `MS3_URL`, `MS4_URL` et `MS6_URL`. Dans ce mode, `DISCOVER_DEPENDENCIES=true` permet à Python de résoudre directement les services via Eureka.

### Lecture et statut dans MS4

Dans Compose, configurer `SOUMISSION_INTERNAL_TOKEN` dans `infrastructure/.env`. MS4 et le composant Feign utilisent cette valeur commune. Feign envoie `X-Internal-Token` uniquement à MS4 pour lire le code et transmettre le statut. `MS5_FEIGN_INTERNAL_TOKEN` protège le lien FastAPI → Feign et doit avoir une valeur distincte. En mode Python direct, configurer `SOUMISSION_INTERNAL_TOKEN` dans le `.env` de MS5.

### Contrat RabbitMQ

Le consommateur démarre quand `RABBITMQ_URL` est défini. Le profil Compose `services` fournit le broker, configure cette URL et active le mode RabbitMQ de MS4. `RABBITMQ_PASSWORD` permet de remplacer le mot de passe de développement. Utiliser une valeur compatible avec une URL AMQP.

- Exchange direct durable `challengehub.submissions`.
- Clé de routage `submission.created`, file durable `execution.requests`.
- Corps JSON `{"soumissionId":"s1"}`. Le publisher de MS5 envoie un message persistant et attend la confirmation de RabbitMQ. Un broker indisponible entraîne un **503** sur la route de publication. Un autre service peut également publier sur cet exchange.
- MS5 confirme le message après le traitement et ignore une nouvelle livraison déjà terminée. Après un échec, une nouvelle tentative est permise. Les messages rejetés aboutissent dans `execution.failed`, d'où ils peuvent être examinés puis republiés.

### Contrôle d'accès Keycloak

Compose active la vérification JWT par défaut. Pour configurer un autre issuer, définir `KEYCLOAK_ISSUER` en local ou `MS5_KEYCLOAK_ISSUER` dans Compose. Le jeton doit être signé par le realm RS256 configuré et contenir l'audience `execution-service` (via un mapper d'audience Keycloak). Les rôles du realm contrôlent l'accès. `MS4` peut déclencher une exécution par HTTP, et `ADMIN` ou `EXECUTION_OPERATOR` peut appeler les routes métier. Un participant peut lire un résultat quand MS4 renvoie `participantKeycloakId` égal au `sub` de son jeton. Sans ce champ, la lecture est refusée. Les routes de santé restent publiques. En local, un issuer vide permet de tester l'API seule.

## Tests

Depuis la racine du projet, utilise un conteneur de test temporaire :

```bash
docker compose -f infrastructure/docker-compose.yml --profile services \
  run --rm --no-deps --build execution-service python -m pytest -q
```

La suite utilise SQLite en mémoire et des clients simulés. Elle ne dépend pas de MySQL, de RabbitMQ, de Keycloak ni des autres services en cours d’exécution. Depuis un environnement Python local déjà configuré, `python -m pytest -q` lance la même suite.

## État

- Fait : API, modèle de données, migration, clients résilients, Eureka, renvoi des scores.
- L'exécution utilise un conteneur jetable sans réseau, en lecture seule, avec limites CPU, mémoire, processus, temps et sortie.
- `GET /api/executions/meilleures?problemeId=` renvoie la meilleure exécution terminée par équipe, triée par score décroissant.
- Le flux connecté nécessite une soumission existante dans MS4, ses tests dans MS3 et un récepteur de scores dans MS6.

MS6 utilise CLASSEMENT_INTERNAL_TOKEN pour recevoir les scores via X-Internal-Token. Compose partage ce secret avec le composant Feign. En mode Python direct, le client MS6 lit la même variable. Le classement conserve les meilleurs résultats et les points dans PostgreSQL. Sa validation finale attend les membres des équipes de MS2 et transmet les participations à MS7.

### Démonstration automatique MS3 → MS5 → MS6

Dans Swagger, POST /api/executions/evaluate/{probleme_id}/score accepte code, langage, hackathonId et equipeId. soumissionId est facultatif et sera généré. L’appel récupère le problème et ses tests dans MS3, persiste le résultat puis transmet le score à MS6. La réponse inclut soumissionId, les résultats avec sorties cachées masquées, et scoreTransmis. Si MS6 est indisponible, le planificateur retente l’envoi. Un soumissionId déjà utilisé renvoie 409. Cette démonstration utilise les droits administrateur quand JWT est activé, et crée directement une exécution sans passer par MS4. Elle modifie le classement de l’équipe choisie.

## Parcours Swagger : Feign, RabbitMQ, Keycloak et notifications

Ouvrir http://localhost:8085/docs. Les groupes numérotés suivent l’ordre de test.
**Authorize → KeycloakLogin** ouvre la connexion Keycloak (client public
`execution-swagger`, Authorization Code + PKCE). Localement, le compte
`execution-demo` porte uniquement le rôle `EXECUTION_OPERATOR` ; son mot de passe
est dans `infrastructure/.env`, clé `MS5_SWAGGER_DEMO_PASSWORD`. Aucun secret OAuth
n’est à saisir. Un Bearer JWT existant ADMIN/EXECUTION_OPERATOR fonctionne aussi.
Les nouveaux clients/mappers sont appliqués au realm local ; le realm exporté
contient la définition pour les installations neuves, sans le compte/mot de passe local.

| Groupe | Route | Services distants et effet |
| --- | --- | --- |
| 01 — local | `POST /api/executions/evaluate` | Aucun MS, code + tests dans le corps, pas de persistance |
| 02 — un MS | `GET /api/executions/communications/hackathons/{id}` | MS2 seulement, lecture du hackathon via Feign/Eureka |
| 02 — un MS | `POST /api/executions/evaluate/{problemeId}` | MS3 seulement, code exécuté avec ses tests ; sorties cachées masquées |
| 03 — plusieurs MS | `GET /api/executions/communications/hackathons/{id}/classement` | MS2 puis MS6, lecture sans écriture |
| 03 — plusieurs MS | `POST /api/executions/evaluate/{problemeId}/score` | MS3 puis MS6, résultat MySQL et score transmis automatiquement |
| 04 — complet | `POST /api/executions` | Lit le code de MS4, les tests MS3, notifie MS4 et transmet le score MS6 |
| 05 — asynchrone | `POST /api/executions/requests` | Publisher RabbitMQ → consumer MS5 → même flux complet via Feign |
| 06 — suivi | `GET /api/executions/{soumissionId}` | Verdict, tests masqués et `scoreTransmis` |
| 06 — notifications | `GET /api/executions/communications/notifications?soumissionId=...` | Outbox MS4 et RabbitMQ : destination, tentatives, succès/en attente |

**JSON local, sans autre MS :**

```json
{"langage":"PYTHON","code":"a,b=map(int,input().split())\nprint(a+b)","tests":[{"id":"somme","input":"2 3","output":"5","poids":1}]}
```

**JSON MS3 seul**, sur `evaluate/2` si le problème 2 est bien une somme :

```json
{"langage":"PYTHON","code":"a,b=map(int,input().split())\nprint(a+b)"}
```

**JSON MS3 + MS6**, sur `evaluate/2/score` :

```json
{"hackathonId":1,"equipeId":901,"langage":"PYTHON","code":"a,b=map(int,input().split())\nprint(a+b)"}
```

Adapter les identifiants aux données réelles. Omettre `soumissionId` pour en générer
un à chaque essai. Cette route ne crée pas de soumission dans MS4. Elle ne vérifie
pas l’inscription d’équipe dans MS2 : le flux normal de soumission assure ce contrôle
côté MS4. Les routes de lecture MS2/MS6 ne créent aucune donnée.

**JSON flux complet Feign ou RabbitMQ :**

```json
{"soumissionId":"ID_REEL_MS4"}
```

Utiliser deux soumissions différentes pour comparer les deux modes : une soumission
n’est exécutée qu’une fois. Un `202` RabbitMQ confirme la publication, pas une
exécution réussie. Un identifiant inexistant sera rejeté pendant le traitement.
La création normale d’une soumission dans MS4 reste dépendante des endpoints
inscriptions/membres de MS2 ; leur absence n’est pas corrigée par MS5.

### Notification et reprise

Les statuts MS4 (`EXÉCUTÉE` ou `ERREUR`) et l’événement de fin sont enregistrés dans
`execution_notifications` dans la même transaction que le résultat/erreur.
La tâche planifiée réessaie les notifications non envoyées et les scores MS6.
Le token interne vers MS4 reste géré par le client Feign existant.

RabbitMQ : exchange **topic** `challengehub.executions`, routing keys
`execution.completed` / `execution.failed`, queue durable `execution.notifications`.
Le message contient `eventId`, les identifiants métier, verdict et pourcentage ;
il ne contient ni code, ni entrée/sortie de test. `envoyee=true` confirme
l’acceptation par RabbitMQ, pas la lecture par une application externe. Les
consommateurs doivent dédupliquer avec `eventId` : une panne après publication et
avant commit peut entraîner un doublon. MS5 n’envoie pas d’email ; les notifications
ici sont le statut MS4 et les événements RabbitMQ.

Dans l’interface RabbitMQ http://localhost:15672, regarder `execution.requests`,
`execution.failed` et `execution.notifications`. Ne pas purger une queue pour tester.

```sh
docker compose -f infrastructure/docker-compose.yml --profile services up -d --build execution-feign execution-service
docker compose -f infrastructure/docker-compose.yml run --rm --no-deps execution-service python -m pytest -q
```

Aucun changement MS4 n’est nécessaire pour ces ajouts MS5.

## Voir les écritures dans les bases

`GET /api/executions` accepte maintenant aussi `soumissionId` et `hackathonId`.
Chaque réponse expose la clé MySQL `executionId`, les identifiants du contexte et
`creeLe`. `GET /api/executions/{soumissionId}/soumission` lit la source dans MS4 via
Feign sans le modifier. Voir le [parcours avant/après multi-services](../../documentation/technical/verification-donnees-swagger.md).

### Contrat des verdicts et accès interne

Le verdict public actuel est `TIMEOUT` (équivalent fonctionnel de `TIME_LIMIT_EXCEEDED` dans le cahier). Les autres verdicts sont `ACCEPTED`, `WRONG_ANSWER`, `RUNTIME_ERROR` et `COMPILATION_ERROR`. Le statut par test `MEMORY_LIMIT` produit un verdict global `RUNTIME_ERROR`. Ces noms sont conservés pour éviter de casser les clients et les résultats persistés ; une éventuelle migration du vocabulaire doit être coordonnée.

`GET /api/executions/meilleures` est une lecture interne autorisée pour MS4, ADMIN ou EXECUTION_OPERATOR sur MS5 et bloquée par la Gateway. Pour consulter les solutions côté organisateur, utiliser `GET /api/soumissions/meilleures` : MS4 vérifie le propriétaire du hackathon.
