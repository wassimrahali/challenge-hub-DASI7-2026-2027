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
