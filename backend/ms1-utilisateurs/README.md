# MS1 — Utilisateurs

Service Spring Boot 3 / Java 17 pour gérer les utilisateurs et leurs profils (CRUD) et valider les entreprises. Les données sont enregistrées dans PostgreSQL.

## Démarrage avec Docker Compose

Depuis la racine du dépôt :

```bash
docker compose -f infrastructure/docker-compose.yml --profile services up --build -d postgres user-service api-gateway
```

## Swagger

- MS1 directement : http://localhost:8081/swagger-ui.html
- Sélecteur Swagger via la Gateway : http://localhost:8080/swagger-ui.html
- Spécification OpenAPI : http://localhost:8081/v3/api-docs

## CRUD utilisateurs

| Méthode | Endpoint | Action |
| --- | --- | --- |
| `POST` | `/api/utilisateurs/inscription` | Créer un utilisateur |
| `GET` | `/api/utilisateurs` | Lister les utilisateurs |
| `GET` | `/api/utilisateurs/{id}` | Lire un utilisateur |
| `PUT` | `/api/utilisateurs/{id}` | Modifier un utilisateur et son profil |
| `DELETE` | `/api/utilisateurs/{id}` | Supprimer un utilisateur |

### Créer un participant

`POST /api/utilisateurs/inscription`

```json
{
  "nom": "Houssein Test",
  "email": "houssein.test@example.com",
  "role": "PARTICIPANT",
  "ecole": "ESPRIT",
  "githubUrl": "https://github.com/example",
  "bio": "Participant de test"
}
```

La réponse `201` contient l'identifiant généré. Utilise-le ensuite pour lire, modifier ou supprimer l'utilisateur.

### Modifier un utilisateur

`PUT /api/utilisateurs/{id}` remplace les informations modifiables du compte. Le rôle et le statut sont conservés. Pour un organisateur, `nomEntreprise` est obligatoire.

```json
{
  "nom": "Houssein Test",
  "email": "houssein.test@example.com",
  "ecole": "ESPRIT",
  "githubUrl": "https://github.com/example",
  "bio": "Participant mis à jour"
}
```

La suppression efface aussi le profil participant ou entreprise associé.

Pour inscrire une entreprise, choisir `role: "ORGANISATEUR"` et fournir `nomEntreprise`; son profil commence en attente. `PATCH /api/entreprises/{id}/validation` la valide.

`keycloakId` est facultatif et peut référencer un utilisateur Keycloak existant. Ce service n'effectue pas encore la création de comptes dans Keycloak.
