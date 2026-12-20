# MS6 Classement

Service NestJS et PostgreSQL, port 8086. Swagger est disponible sur http://localhost:8086/docs.

MS5 transmet le pourcentage calculé. MS6 lit les points du problème dans MS3, conserve le meilleur pourcentage par équipe et problème, puis calcule les points et le rang. Les écritures concurrentes et la validation sont sérialisées par hackathon. Les égalités sont départagées par la date à laquelle l’équipe a atteint son score. Une nouvelle livraison du meilleur score conserve cette date.

## Routes

- POST /api/classements/scores reçoit hackathonId, equipeId, problemeId, soumissionId et pourcentage. Les identifiants externes sont des chaînes. Le pourcentage accepte la chaîne décimale envoyée par MS5.
- GET /api/classements/{hackathonId} retourne equipeId, totalPoints, rang, valide et problemesResolus.
- GET /api/classements/{hackathonId}/resolveurs?problemeId= retourne les identifiants numériques des équipes ayant atteint 100 %, selon le contrat MS7.
- POST /api/classements/{hackathonId}/validation exige un jeton ADMIN ou celui de l’organisateur. MS2 doit indiquer un hackathon clôturé et exposer GET /api/equipes/{equipeId}/membres avec utilisateurId ou userId. La validation fige les scores et programme les participations vers MS7.
- DELETE /api/classements/{hackathonId}/equipes/{equipeId}/problemes/{problemeId} permet au gestionnaire de supprimer un score avant validation.

Les POST scores successifs assurent création et mise à jour du meilleur résultat. Le jeton partagé CLASSEMENT_INTERNAL_TOKEN authentifie MS5 via X-Internal-Token. Les jetons Keycloak pour MS6 exigent l’audience classement-service et les rôles MS5, ADMIN ou ORGANISATEUR suivant l’action.

## Communications et reprise

Les clients HTTP résolvent les services via Eureka. Des URL explicites sont possibles avec PROBLEME_SERVICE_URL, HACKATHON_SERVICE_URL et TALENT_SERVICE_URL. Les appels ont un délai limité et trois tentatives.

Une table PostgreSQL conserve les événements à publier et les participations à envoyer à MS7. Le planificateur retente avec temporisation croissante. RabbitMQ utilise l’exchange topic challengehub.rankings et la file durable classements.events. Les messages possèdent un eventId stable pour permettre la déduplication. MS7 reçoit son contrat ParticipationRequest par HTTP avec un jeton de compte de service de rôle MS6. Configurer MS6_CLIENT_SECRET et éventuellement MS6_CLIENT_ID et MS6_TOKEN_URI.

## Docker

Depuis la racine du projet, lancer docker compose -f infrastructure/docker-compose.yml --profile services up -d --build classement-service. PostgreSQL doit contenir classement_db, déjà déclaré dans le script d’initialisation du projet. Le service crée ses tables au démarrage.

Pour les tests d’intégration, définir DATABASE_URL vers une base PostgreSQL de test, puis lancer npm run test:integration. La suite utilise un hackathon temporaire et supprime ses données. Les services voisins sont simulés dans ce test.

## Vérifier dans Swagger

Dans http://localhost:8080/swagger-ui.html, sélectionner MS6. Les résumés des opérations identifient MS3, MS5, MS2 et MS7.

Après le scénario du README MS3, GET /api/classements/{hackathonId} doit afficher l’équipe 901 et ses points. GET /api/classements/{hackathonId}/resolveurs avec problemeId égal au problème évalué doit contenir 901.

Pour envoyer manuellement un score de test via POST /api/classements/scores, Authorize accepte un JWT d’audience classement-service et rôle MS5/ADMIN, ou le secret CLASSEMENT_INTERNAL_TOKEN dans le champ internal. Depuis ton terminal, docker compose -f infrastructure/docker-compose.yml exec -T classement-service node -e 'console.log(process.env.CLASSEMENT_INTERNAL_TOKEN)' affiche cette valeur. Le corps est par exemple :

```json
{"hackathonId":"1","equipeId":"902","problemeId":"2","soumissionId":"swagger-score-902","pourcentage":50}
```

Adapter les identifiants au problème existant. Pour un problème à 100 points, l’équipe obtient 50 points. Refaire l’appel avec pourcentage=25 et un autre soumissionId conserve les 50 points, puis pourcentage=100 augmente le total à 100. Chaque appel vérifie les points du problème auprès de MS3.

POST /api/classements/{hackathonId}/validation ne prend aucun JSON. Utiliser un JWT ADMIN ou ORGANISATEUR de l’audience classement-service. MS2 doit fournir le statut CLOTURE, puis les membres via GET /api/equipes/{equipeId}/membres. Les contrats MS2 sont maintenant implémentés : MS6 vérifie aussi l’équipe et son inscription. Les participations sont transmises automatiquement à MS7 via une outbox PostgreSQL et un JWT MS6. Le jeton interne de score ne donne pas les droits de validation. Une fois validé, le classement est figé.

## Consulter les données enregistrées

- `GET /api/classements` : hackathons ayant un classement en base et nombres de scores/équipes.
- `GET /api/classements/scores` : meilleurs scores persistés, filtres `hackathonId`, `equipeId`, `problemeId`, `soumissionId`, `limit` et `offset`. JWT avec audience `classement-service` et rôle ADMIN, ORGANISATEUR, MS5 ou EXECUTION_OPERATOR requis.
- `GET /api/classements/{hackathonId}` : agrégat des points et rangs.

Swagger propose une connexion PKCE `keycloak-login`, client public `execution-swagger`.
Une tentative moins bonne ou égale ne remplace pas la soumission retenue dans MS6.
Voir le [parcours avant/après](../../documentation/technical/verification-donnees-swagger.md).
