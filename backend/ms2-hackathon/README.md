# MS2 — Contrats hackathons, équipes et inscriptions

Spring Boot, PostgreSQL, Eureka et JWT Keycloak. Swagger : http://localhost:8082/swagger-ui.html.

Ce complément permet à MS3 de vérifier le propriétaire du hackathon, et à MS6 de
valider réellement les équipes avant d’alimenter Talent. MS4 n’a pas été modifié.

## API

| Méthode / route | Usage |
| --- | --- |
| `GET /api/hackathons/{id}` | Contexte et organisateur, lus par MS3/MS4/MS6 |
| `PATCH /api/hackathons/{id}/statut` | Transitions BROUILLON → INSCRIPTIONS_OUVERTES → EN_COURS → CLOTURE |
| `POST /api/equipes` | Créer une équipe d’un hackathon |
| `GET /api/equipes?hackathonId=...` | Lister les équipes persistées |
| `GET /api/equipes/{id}` | Vérifier le hackathon de l’équipe |
| `POST /api/equipes/{id}/membres` | Vérifier le participant MS1 via Eureka puis l’ajouter |
| `GET /api/equipes/{id}/membres` | Identifiants des membres réels, lus par MS4/MS6 |
| `POST /api/inscriptions` | Inscrire une équipe non vide pendant les inscriptions |
| `GET /api/inscriptions?equipeId=...` | Vérifier les inscriptions de l’équipe |
| `DELETE /api/equipes/{id}` | Supprimer avant le démarrage |

Les lectures retournent des données PostgreSQL réelles, sans email de membre.
Les écritures requièrent un JWT d’audience `hackathon-service`, ORGANISATEUR
propriétaire (`userId` numérique) ou ADMIN. Les routes CRUD existantes de hackathon
sont également protégées. Les données existantes sont conservées.

L’UUID `utilisateurId` vient de MS1. `userId` numérique est facultatif et sert
uniquement à la compatibilité avec MS4. MS6 transmet l’UUID à MS7, qui l’utilise
pour consulter le vrai profil MS1. Un participant ne peut appartenir à deux équipes
du même hackathon. Taille maximale, doublons et gel des membres après démarrage
sont vérifiés sous verrou du hackathon.

Le hackathon clôturé conserve son historique. Les opérations MS2 ne valident pas
le classement automatiquement : utiliser ensuite le POST de validation dans MS6.

## Démonstration et tests

Dans Authorize, utiliser le client `execution-swagger`, compte
`organisateur-demo`. Mot de passe local : `DEMO_ORGANISATEUR_PASSWORD` dans le
fichier ignoré `infrastructure/.env`. Aucun rôle ADMIN n’a été ajouté.

Voir [le parcours complet et ses JSON](../../documentation/technical/communications-completes-swagger.md).

```sh
mvn -f backend/ms2-hackathon/pom.xml clean test
docker build --target tests -t hackathon-tests backend/ms2-hackathon
```

Les six tests couvrent les droits du propriétaire, les transitions, les
inscriptions, les limites d’équipe, le gel des membres et la lecture MS1.
