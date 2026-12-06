# MS5 — Exécution

Service FastAPI qui exécute le code soumis (Python ou Java) contre les tests d'un problème et calcule le pourcentage de réussite. Port **8085**, base MySQL `execution_db`, enregistré dans Eureka. Le code est récupéré depuis MS4 et les tests depuis MS3; Docker Engine est requis pour l'exécuter dans un runner isolé.

## Flux

1. MS4 appelle `POST /api/executions` avec `{"soumissionId": "..."}` → réponse **202** immédiate.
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
- Évaluation locale sans MS3/MS4/MS6 : `POST http://localhost:8085/api/executions/evaluate`
- Historique filtrable et paginé : `GET http://localhost:8085/api/executions`
- Détail : `GET http://localhost:8085/api/executions/{soumissionId}`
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

## Tests

```bash
pytest
```

Les tests utilisent SQLite en mémoire et de faux clients MS3/MS4/MS6 : ni MySQL ni les autres services ne sont nécessaires.

## État

- Fait : API, modèle de données, migration, clients résilients, Eureka, renvoi des scores.
- L'exécution utilise un conteneur jetable sans réseau, en lecture seule, avec limites CPU, mémoire, processus, temps et sortie.
- `GET /api/executions/meilleures?problemeId=` renvoie la meilleure exécution terminée par équipe, triée par score décroissant.
- Le contrôle d'accès 403 sur `GET /api/executions/{soumissionId}` attend que MS4 expose l'identifiant du participant propriétaire dans sa réponse de soumission. Le contrat actuel expose seulement l'identifiant d'équipe.
