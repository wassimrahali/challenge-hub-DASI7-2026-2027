# ChallengeHub Keycloak (local development)

`realm-export/challengehub-realm.json` defines the `challengehub` realm, its
realm roles, OAuth clients, audience and user-attribute mappers, and three local
test users. These fixed credentials and passwords are for local development
only. Replace them before deploying anywhere shared or public.

The Keycloak service in `infrastructure/docker-compose.yml` already mounts
`./keycloak/realm-export` at `/opt/keycloak/data/import` and runs
`start-dev --import-realm`; no Compose change is needed for importing this file.
From the repository root, start Keycloak and its database with:

```powershell
Set-Location .\infrastructure
docker compose up -d keycloak-db keycloak
```

Set `KC_DB_NAME`, `KC_DB_USER`, `KC_DB_PASSWORD`, `KEYCLOAK_ADMIN`, and
`KEYCLOAK_ADMIN_PASSWORD` in `infrastructure/.env` before starting. Keycloak
imports the realm when it does not already exist. Since realm import does not
overwrite an existing realm, changed exports may require manual import or a
fresh local Keycloak database.

## Clients and local secrets

| Client ID | Purpose | Client secret | `infrastructure/.env` variable |
|---|---|---|---|
| `gateway` | Gateway/resource-server identity; no OAuth client flow is enabled | None | None |
| `soumission-service` | MS4 confidential client; direct grants and service accounts enabled | `dev-only-soumission-service-2026` | `SOUMISSION_SERVICE_CLIENT_SECRET` |
| `execution-service` | MS5 API audience | None | None |
| `execution-feign` | MS5 service account for protected MS3 calls; realm role `MS5` | `dev-only-execution-feign-2026` | `MS5_MS3_CLIENT_SECRET` |
| `probleme-service` | MS3 API audience | None | None |
| `classement-service` | MS6 service account; realm role `MS6` | `dev-only-classement-service-2026` | `MS6_CLIENT_SECRET` |
| `ms4-execution-client` | MS4 service account for MS5; realm role `MS4` | `dev-only-ms4-execution-client-2026` | `MS4_EXECUTION_CLIENT_SECRET` |
| `challengehub-frontend` | Public frontend client, authorization code with PKCE S256 | None | None |

`SOUMISSION_SERVICE_CLIENT_SECRET` and `MS4_EXECUTION_CLIENT_SECRET` are
documented for local use but are not currently wired into the corresponding
MS4 Compose service configuration. The MS4 service must add an OAuth2 client
registration named `ms5` using client ID `ms4-execution-client`,
`MS4_EXECUTION_CLIENT_SECRET`, and the client-credentials grant before its
Feign interceptor can obtain a bearer token. The frontend redirect URI is
`http://localhost:4200/*`.

The default `roles` client scope includes realm roles in access tokens as
`realm_access.roles`. The default `user-id-claims` scope maps the numeric
`user_id` user attribute to the access token; it also emits `userId` for MS6,
whose current organizer check reads that camel-case claim.

## Test-user password tokens

From the repository root, these PowerShell commands request access tokens
using the confidential `soumission-service` client and its local direct-grant
secret:

```powershell
$tokenUri = 'http://localhost:8180/realms/challengehub/protocol/openid-connect/token'

$participantToken = Invoke-RestMethod -Method Post -Uri $tokenUri `
  -ContentType 'application/x-www-form-urlencoded' -Body @{
    grant_type = 'password'
    client_id = 'soumission-service'
    client_secret = 'dev-only-soumission-service-2026'
    username = 'participant1'
    password = 'Local-Participant1-2026!'
    scope = 'openid'
  }
$participantToken.access_token

$organisateurToken = Invoke-RestMethod -Method Post -Uri $tokenUri `
  -ContentType 'application/x-www-form-urlencoded' -Body @{
    grant_type = 'password'
    client_id = 'soumission-service'
    client_secret = 'dev-only-soumission-service-2026'
    username = 'organisateur1'
    password = 'Local-Organisateur1-2026!'
    scope = 'openid'
  }
$organisateurToken.access_token

$adminToken = Invoke-RestMethod -Method Post -Uri $tokenUri `
  -ContentType 'application/x-www-form-urlencoded' -Body @{
    grant_type = 'password'
    client_id = 'soumission-service'
    client_secret = 'dev-only-soumission-service-2026'
    username = 'admin1'
    password = 'Local-Admin1-2026!'
    scope = 'openid'
  }
$adminToken.access_token
```

## Client-credentials tokens

The MS4-to-MS5 service account receives realm role `MS4` and audience
`execution-service`:

```powershell
$tokenUri = 'http://localhost:8180/realms/challengehub/protocol/openid-connect/token'
$ms4Token = Invoke-RestMethod -Method Post -Uri $tokenUri `
  -ContentType 'application/x-www-form-urlencoded' -Body @{
    grant_type = 'client_credentials'
    client_id = 'ms4-execution-client'
    client_secret = 'dev-only-ms4-execution-client-2026'
  }
$ms4Token.access_token
```

To check the MS5-to-MS3 client credentials, request a token for
`execution-feign` using secret `dev-only-execution-feign-2026`; it has realm
role `MS5` and audience `probleme-service`. For MS6, use client ID
`classement-service` and secret `dev-only-classement-service-2026`; its account
has realm role `MS6`.

## Issuer, audiences, and Compose settings

Use the public issuer value
`http://localhost:8180/realms/challengehub`. `KEYCLOAK_PUBLIC_URL` should
remain `http://localhost:8180` so issued tokens use that issuer. In
`infrastructure/.env`, set:

```dotenv
MS5_KEYCLOAK_ISSUER=http://localhost:8180/realms/challengehub
MS3_KEYCLOAK_ISSUER=http://localhost:8180/realms/challengehub
```

`MS5_KEYCLOAK_ISSUER` enables JWT validation in MS5 (its expected audience is
`execution-service`). `MS3_KEYCLOAK_ISSUER` supplies the MS3 issuer setting
through Compose. MS4 reads `KEYCLOAK_ISSUER_URI` and defaults to the same
issuer; MS7 and the API Gateway also default to it. If overriding those
settings explicitly, use the same public issuer value for `KEYCLOAK_ISSUER_URI`.

The internal JWKS URL is
`http://keycloak:8080/realms/challengehub/protocol/openid-connect/certs`.
Compose already provides it through
`SPRING_SECURITY_OAUTH2_RESOURCESERVER_JWT_JWK_SET_URI` to Spring services,
`KEYCLOAK_JWKS_URI` to MS3/MS6, and `KEYCLOAK_JWKS_URL` to MS5. Do not use the
internal Docker hostname as the token issuer.

For MS5's Feign client to load its MS3 client-credentials registration, also
set `MS5_FEIGN_PROFILE=ms3-keycloak` and
`MS5_MS3_CLIENT_SECRET=dev-only-execution-feign-2026`. The Compose default
profile is `default`; without the profile override, that OAuth2 registration
is not activated.

## MS7 Talent

MS7 validates audience `talent-service`. The exported `classement-service` account
has this audience for participation delivery. `talent-swagger` is a public PKCE
client for Swagger at localhost:8087 (no client secret). For owner access, set the
Keycloak user attribute `ms1_user_id` to the user's UUID from MS1; the dedicated
string mapper preserves the older numeric claims used by other services.
See [the MS7 test walkthrough](../../backend/ms7-talent/README.md).
Existing realms require applying the new client/mappers; startup import does not
update an already existing realm.

## MS5 Swagger

`execution-swagger` is a public Authorization Code + PKCE client for
http://localhost:8085/docs. Its default scopes include `basic` (required to emit
`sub` on current Keycloak), `roles` and an `execution-service` audience mapper.
Role `EXECUTION_OPERATOR` permits the MS5 test and administration routes without
assigning realm `ADMIN`. The local `execution-demo` password is stored only in the
ignored `infrastructure/.env` as `MS5_SWAGGER_DEMO_PASSWORD`; the realm export does
not contain that account or its password. Compose now enables MS5 JWT validation
by default.

## Identités métier et communications MS2/MS3/MS6/MS7

Le profil utilisateur déclaré dans `user-profile.json` et le composant
`declarative-user-profile` du realm exporté définissent `user_id` numérique et
`ms1_user_id` UUID comme attributs **éditables uniquement par admin**. Le scope
`user-id-claims` les transmet. Ils ne doivent jamais devenir modifiables depuis
le formulaire de profil d’un utilisateur.

`execution-swagger` dispose des audiences MS2/MS3/MS5/MS6/MS7 et de retours OAuth
localhost pour les Swagger correspondants. Les droits restent limités par les
rôles. Les comptes locaux `organisateur-demo` et `candidat-demo` ont des profils
MS1 réels ; leurs mots de passe sont stockés seulement dans le `.env` ignoré.
Le realm exporté ne contient pas ces mots de passe locaux. Voir le
[parcours complet](../../documentation/technical/communications-completes-swagger.md).

## Swagger global à rôles restreints

Le client public `challengehub-swagger` utilise PKCE S256 et le seul retour
`http://localhost:8080/webjars/swagger-ui/oauth2-redirect.html`.
`fullScopeAllowed=false` ; les scope mappings autorisent uniquement les rôles
PARTICIPANT, ORGANISATEUR et EXECUTION_OPERATOR déjà détenus par l’utilisateur.
Aucun rôle ADMIN ou rôle de service n’est émis et aucun rôle utilisateur n’est
ajouté. Les audiences sont limitées aux validateurs MS2/MS3/MS5/MS6/MS7.
Voir le [guide global](../../documentation/technical/swagger-global.md).
