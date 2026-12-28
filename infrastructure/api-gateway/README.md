# Gateway et Swagger global

http://localhost:8080/swagger-ui.html → **Application complète**.

La Gateway assemble les OpenAPI des sept MS via leurs noms Eureka, isole leurs
composants/références et publie `/openapi/application.json`. Les sept documents
sources restent sélectionnables. Aucun changement dans le code MS4.

`/api/platform/scenarios`, `/services` et `/health/{service}` sont des lectures
protégées par JWT. Le catalogue OpenAPI est public comme les Swagger sources.
Les routes internes sont signalées dans les descriptions et restent bloquées par
la Gateway. Les chemins de découverte automatiques sont désactivés ; les routes
explicites `lb://` utilisent toujours Eureka.

Le login utilise le client public PKCE `challengehub-swagger`, limité aux rôles
utilisateur existants PARTICIPANT, ORGANISATEUR, EXECUTION_OPERATOR. Aucun rôle
ADMIN ou de service n’est attribué/émis par ce client.

[Guide complet, comptes, JSON et vérifications](../../documentation/technical/swagger-global.md).

```sh
docker compose -f infrastructure/docker-compose.yml build api-gateway
docker compose -f infrastructure/docker-compose.yml up -d --no-deps api-gateway
python3 infrastructure/api-gateway/tests/check_catalog.py
```

### Origine des requêtes Swagger

Les sept documentations individuelles exposées par la Gateway remplacent les serveurs Docker par `/` et retirent les surcharges au niveau des chemins/opérations. Le navigateur utilise ainsi le même hôte Gateway, sans tenter de résoudre un nom de conteneur. Le test `tests/check_catalog.py` vérifie cette règle pour chaque service.

### Validation devant l’enseignant

La définition primaire **Validation - Communications** utilise `/openapi/validation.json` : 24 opérations réelles, six sections, un seul schéma Keycloak, exemples issus du scénario préparé et routes internes signalées comme refus attendu. La vue Application complète et les sept sélecteurs natifs restent disponibles. La vue de validation documente les contrats ; elle ne contourne aucun contrôle et n’exécute aucune action automatiquement.

Le guide `/api/platform/scenarios` décrit les tests de sécurité et les commandes stop/start du consommateur pour observer le message RabbitMQ en attente. Tests de documentation : `python3 infrastructure/api-gateway/tests/check_catalog.py` et `python3 infrastructure/api-gateway/tests/check_validation.py`.
