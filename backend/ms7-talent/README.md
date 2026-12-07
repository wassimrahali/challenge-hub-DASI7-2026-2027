# Microservice Talent (MS7)

Spring Boot 3 service for MongoDB-backed participant portfolios and recruiter workflows.

## Endpoints

- `GET /api/portfolios/{userId}` — portfolio visible to its owner/admin or to recruiters when public.
- `PATCH /api/portfolios/{userId}/visibilite` — update visibility (`{"visible": true}`), restricted to the owner/admin.
- `POST /api/portfolios/participations` — upsert validated results for a participant and hackathon; internal scope or admin required.
- `GET /api/recrutements/candidats?hackathonId={id}&top={n}&problemeResolu={true|false}` — list visible participants, sorted by rank and score.
- `POST /api/recrutements` — preselect a visible candidate and send an email; duplicate selections for a hackathon return `409`.

Requests require a Keycloak JWT. JWT roles in `realm_access.roles` are mapped to `ROLE_*`; the `ORGANISATEUR` and `ADMIN` roles can use recruiter operations. For owner access, the token must provide `userId`, `user_id`, or `id` matching the MS1 user ID (a numeric `sub` is also accepted).

`problemeResolu=true` selects participants who solved at least one problem; `false` selects those who solved none. The portfolio stores the validated count of solved problems, not per-problem identifiers.

## Configuration

Set `MONGODB_URI`, `KEYCLOAK_ISSUER_URI`, `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, and `MAIL_FROM` for deployment. Eureka and Config Server addresses can be overridden with `EUREKA_SERVER_URL` and `CONFIG_SERVER_URL`.

Run locally with `mvn spring-boot:run`; OpenAPI UI is available at `/swagger-ui.html`.