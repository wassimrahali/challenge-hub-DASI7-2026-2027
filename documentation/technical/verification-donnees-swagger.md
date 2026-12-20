# Vérifier les enregistrements après une exécution

Les routes ci-dessous lisent les vraies bases des services. Elles ne créent pas de
soumission, ne relancent pas une exécution, ne recalculent pas le classement et
n’envoient pas d’email. Aucun changement MS4 n’est requis pour les utiliser.

| Service / base | Swagger | Lectures à utiliser |
| --- | --- | --- |
| MS5 / MySQL | http://localhost:8085/docs | `GET /api/executions`, `GET /api/executions/{soumissionId}`, `GET /api/executions/{soumissionId}/soumission` |
| MS3 / PostgreSQL | http://localhost:8083/swagger-ui.html | `GET /api/problemes`, `GET /api/problemes/{id}`, `GET /api/problemes/{id}/exemples`, `GET /api/problemes/{id}/cas-tests` |
| MS6 / PostgreSQL | http://localhost:8086/docs | `GET /api/classements`, `GET /api/classements/scores`, `GET /api/classements/{hackathonId}` |
| MS7 / MongoDB | http://localhost:8087/swagger-ui.html | `GET /api/portfolios`, `GET /api/recrutements/historique`, `GET /api/portfolios/{userId}` |

## Comparer avant / après dans Swagger

1. Se connecter à MS5 avec KeycloakLogin, client `execution-swagger`, compte
   `execution-demo`. Le mot de passe local est dans `infrastructure/.env`, clé
   `MS5_SWAGGER_DEMO_PASSWORD`. Les tokens durent cinq minutes : se reconnecter
   en cas de 401.
2. Dans MS3, lire le problème `2` : relever `hackathonId`, `points` et les limites.
   Lire `/api/problemes/2/exemples` pour les inputs et sorties **visibles**.
   `/cas-tests` inclut les cas cachés et reste réservé aux rôles MS5, ADMIN ou à
   l’ORGANISATEUR propriétaire. Le compte de démonstration MS5 n’a pas ces droits.
3. Avant l’exécution, appeler MS5 `GET /api/executions` avec `soumissionId` pour
   constater l’absence d’une ligne. Lire MS6 `GET /api/classements/scores` avec ce
   même identifiant pour comparer les scores persistés.
4. Lancer l’exécution HTTP ou RabbitMQ avec un identifiant **réel** MS4. Après le
   `202`, lire MS5 `GET /api/executions/{soumissionId}` jusqu’à `TERMINEE` puis
   `scoreTransmis=true`.
5. Relire MS5 `GET /api/executions?soumissionId=...`. La réponse contient
   `executionId` (clé MySQL locale), `soumissionId`, `problemeId`, `equipeId`,
   `hackathonId`, `creeLe`, verdict, résultats et pourcentage. Les filtres
   `hackathonId`, `problemeId`, `equipeId`, `statut`, `limit`, `offset` sont aussi
   disponibles. Les exécutions archivées sont exclues.
6. Lire MS5 `GET /api/executions/{soumissionId}/soumission` : MS5 lit le code,
   le langage et le contexte dans MS4 via Feign avec le token interne. Cela ne
   modifie pas MS4. Le `GET /api/soumissions/{id}` existant dans Swagger MS4 est
   aussi disponible avec ses propres droits d’accès.
7. Dans MS6, utiliser Authorize → `keycloak-login`, client `execution-swagger`,
   et le même compte. `GET /api/classements/scores?soumissionId=...` renvoie
   la meilleure ligne persistée : hackathon, équipe, problème, soumission,
   pourcentage, points et date. `GET /api/classements/{hackathonId}` affiche le
   total et le rang. `GET /api/classements` indique les hackathons ayant des
   lignes et leur nombre de scores/équipes.
8. Dans MS5, `GET /api/executions/communications/notifications?soumissionId=...`
   montre les notifications MS4/RabbitMQ persistées et leur état de livraison.

Les fixtures créées pour le test manuel sont `swagger-feign-b172ae58` et
`swagger-rabbitmq-c469d983`, problème 2 / hackathon 1, équipes 99051 et 99052.
Elles ne doivent pas être relancées si elles ont déjà une exécution terminée.

## Ce qui est conservé dans chaque base

- **MS4** : soumission source et statut. MS5 ne crée pas une seconde soumission.
- **MS5** : une exécution par `soumissionId`, avec résultats par test. La route
  `/evaluate` locale et `/evaluate/{id}` ne persistent pas de résultat. La route
  `/evaluate/{id}/score` persiste un identifiant généré dans MS5, sans créer de
  document MS4 ; `/soumission` renvoie alors 404.
- **MS6** : un meilleur score par équipe et problème. Une tentative inférieure ou
  égale ne remplace pas la soumission déjà conservée. Une recherche avec le
  nouvel identifiant peut donc être vide, même si MS5 indique score transmis.
  Filtrer par `hackathonId`, `equipeId` et `problemeId` pour voir la ligne retenue.
- **MS3** : problèmes et inputs/tests, lus par MS5. Une exécution ne les modifie pas.
- **MS7** : portfolios et participations alimentés par MS6 **après validation du
  classement**, pas après chaque exécution. La validation dépend des membres
  d’équipe MS2. Une liste vide n’est donc pas une panne de l’exécution.

## Talent et confidentialité

`GET /api/portfolios` accepte `userId`, `hackathonId`, `limit` et `offset`.
ADMIN voit tous les documents ; ORGANISATEUR voit les portfolios visibles et le
sien ; les autres utilisateurs voient uniquement les leurs. Les filtres et droits
s’appliquent avant la pagination.

`GET /api/recrutements/historique` accepte `userId`, `entrepriseId`, `hackathonId`,
`statut`, `limit` et `offset`. ADMIN voit tout ; un candidat voit ses candidatures ;
un ORGANISATEUR voit aussi celles de son entreprise. La réponse permet de vérifier
`PRESELECTIONNE`, `CONTACTE`, `dateContact` et le nombre de tentatives SMTP.

La connexion Swagger MS7 utilise `talent-swagger`. Le compte `execution-demo` n’a
pas été promu ADMIN ou recruteur et ne voit donc pas les documents privés d’autrui.

## Validation et alimentation Talent maintenant disponibles

Les contrats MS2 d’équipes, membres, inscriptions et statut sont implémentés.
Le parcours réel MS3/MS2 → score MS6 → validation → Talent → MS1/SMTP est testé.
Voir [les comptes, identifiants réels et étapes Swagger](communications-completes-swagger.md).
