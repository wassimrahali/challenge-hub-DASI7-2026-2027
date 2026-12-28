# MS7 — Talent : portfolios et recrutement

Spring Boot 3, MongoDB, OpenFeign/Eureka, JWT Keycloak et Spring Mail.

## Communications

| Flux | Déclencheur | Protection / comportement |
| --- | --- | --- |
| MS6 → MS7 | `POST /api/portfolios/participations` après validation du classement | JWT avec rôle `MS6` ou `ADMIN`, audience `talent-service`. Remplace atomiquement la participation du même hackathon, sans doublon. |
| MS7 → MS6 | `GET /api/recrutements/candidats` avec `top` et/ou `problemeId` | Feign découvre `classement-service` via Eureka ; consulte le classement et/ou les équipes résolveuses. |
| MS7 → MS1 | Planificateur après `POST /api/recrutements` | Feign découvre `user-service` et lit `/api/utilisateurs/{userId}` pour obtenir l’email. Cette lecture est publique dans MS1 actuel. |
| MS7 → SMTP | Planificateur des candidatures | Envoi après persistance MongoDB. Panne : attente et reprise exponentielle jusqu’à 5 minutes entre tentatives. |

La validation automatique MS6 → MS7 utilise les contrats MS2 maintenant disponibles (`GET /api/equipes/{id}`, `/membres` et `/api/inscriptions?equipeId=...`). MS6 exige un hackathon clôturé et une équipe réellement inscrite avec des membres MS1. Le scénario Docker complet est vérifié ; les participations sont transmises par le compte de service MS6.

Les identifiants MS1 sont des **chaînes UUID**, contrairement au `Long` du diagramme initial. Les anciens documents numériques restent lisibles. `equipeId` relie une participation à l’équipe MS6 ; il est nécessaire aux filtres distants. Les anciennes participations sans équipe ne figurent pas dans ces filtres.

## Docker et Swagger

```sh
docker compose -f infrastructure/docker-compose.yml --profile services up -d --build talent-service classement-service
```

- Swagger : http://localhost:8087/swagger-ui.html
- Swagger global : http://localhost:8080/webjars/swagger-ui/index.html
- Emails de développement capturés par Mailpit : http://localhost:8025
- Eureka : http://localhost:8761

`Authorize` permet de coller un Bearer JWT ou de se connecter via `keycloak-login` (OAuth2 Authorization Code + PKCE, client public `talent-swagger`). Le realm importé contient ce client. Un realm déjà créé doit recevoir les nouveaux mappers/client : l’import au démarrage ne remplace pas un realm existant.

Le JWT doit avoir l’issuer `http://localhost:8180/realms/challengehub`, une expiration et l’audience `talent-service`. Le compte propriétaire doit porter son UUID MS1 dans l’attribut Keycloak `ms1_user_id` (mapper de même nom), ou dans le claim `userId` / `user_id`. Un `sub` identique à l’UUID est aussi accepté. Les mappers numériques historiques sont conservés pour les autres services.

L’audience `talent-service` est ajoutée aux clients `classement-service` et `soumission-service` du realm exporté. Le premier utilise le rôle MS6 pour publier les participations. Ne pas utiliser un compte de service MS6 comme compte participant.

## Parcours Swagger

Remplacer `UUID_CANDIDAT` et `UUID_RECRUTEUR` par les vrais identifiants MS1. Utiliser des identifiants de hackathon, problème et équipe existants pour les filtres MS6.

1. Avec le JWT du candidat, `POST /api/portfolios/UUID_CANDIDAT` (sans corps), puis `PATCH /api/portfolios/UUID_CANDIDAT` :

```json
{"badges":["Python"],"competences":["FastAPI","Docker"]}
```

2. Avec le JWT **MS6**, `POST /api/portfolios/participations` :

```json
{
  "userId":"UUID_CANDIDAT",
  "hackathonId":1,
  "titreHackathon":"ChallengeHub",
  "rang":1,
  "score":100,
  "problemesResolus":1,
  "equipeId":901
}
```

3. Avec le JWT candidat, `PATCH /api/portfolios/UUID_CANDIDAT/visibilite` :

```json
{"visible":true}
```

4. Avec le JWT **ORGANISATEUR**, `GET /api/recrutements/candidats?hackathonId=1` lit les participations visibles. Ajouter `top=3` pour les membres des trois premières équipes et `problemeId=2` pour les équipes à 100 % sur ce problème : ces deux filtres déclenchent Feign vers MS6. `problemeResolu=true` filtre seulement le nombre local de problèmes résolus.

5. Avec ce même recruteur, `POST /api/recrutements` :

```json
{"entrepriseId":"UUID_RECRUTEUR","userId":"UUID_CANDIDAT","hackathonId":1}
```

Réponse `201`, statut `PRESELECTIONNE`, `dateContact: null`. Le scheduler récupère l’email dans MS1 puis contacte SMTP. Lire `GET /api/recrutements/{id}` : après succès, statut `CONTACTE` et date renseignée. Mailpit capture l’email sans livraison sur Internet. `GET /api/recrutements?entrepriseId=UUID_RECRUTEUR` liste les candidatures du recruteur. Une seconde présélection du même utilisateur/hackathon renvoie `409` (contrat historique global, indépendamment de l’entreprise).

6. Le propriétaire peut supprimer son portfolio avec `DELETE /api/portfolios/{userId}`. Les candidatures existantes sont conservées.

Sans JWT : `401`. Un autre propriétaire, participant sur une route interne ou recruteur sur un portfolio privé : `403`.

## SMTP réel et reprise

Dans `infrastructure/.env`, configurer `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `SMTP_AUTH`, `SMTP_STARTTLS` et `MAIL_FROM`, puis recréer MS7. Par défaut, Compose utilise **Mailpit local** ; aucun email externe n’est envoyé. En exécution hors Docker, SMTP vaut `localhost:1025` par défaut.

Une candidature persiste même si MS1 ou SMTP échoue. Le worker prend un verrou temporaire MongoDB pour éviter les envois concurrents. Une panne après l’acceptation SMTP et avant l’enregistrement du succès peut produire un email en double : la livraison est au moins une fois.

## Vérification

```sh
mvn -f backend/ms7-talent/pom.xml clean test
docker build --target tests -t talent-tests backend/ms7-talent
```

Tests unitaires : confidentialité, UUID propriétaire, sélection avec participation obligatoire, doublons, filtres Feign et plusieurs membres d’une même équipe du top. Le parcours Docker a été vérifié avec MongoDB isolé, Keycloak réel, MS1 et MS6 réels via Eureka, publications concurrentes et capture SMTP après une panne simulée.

## Consulter les documents MongoDB

`GET /api/portfolios` et `GET /api/recrutements/historique` permettent de lister les
vrais documents enregistrés avec filtres et pagination. Les droits sont appliqués
avant la pagination : propriétaire, recruteur autorisé ou ADMIN. Une exécution MS5
ne crée pas directement de portfolio : MS6 alimente les participations après
validation du classement. Voir le [parcours multi-services](../../documentation/technical/verification-donnees-swagger.md).

### MS7 → MS1 authentifié

Le client Feign UtilisateurClient utilise le compte dédié `talent-ms1` (audience `user-service`). Son token est mis en cache jusqu’à son expiration, avec une marge de 30 secondes. Aucun rôle administrateur n’est nécessaire. Le secret `MS7_MS1_CLIENT_SECRET` reste dans `infrastructure/.env`, ignoré par Git.

Pour le Keycloak local déjà initialisé, exécuter `python infrastructure/keycloak/scripts/configure-communication-clients.py` avec httpx installé. Ce script ajoute le client à audience limitée, synchronise les audiences prévues par le realm versionné et complète les secrets MS4/MS7 sans les afficher ni réinitialiser les utilisateurs.
