> **Vue conseillée pour la validation :** choisir **Validation - Communications** dans le Swagger Gateway. Cette vue est désormais sélectionnée par défaut : six sections, 24 opérations et un seul formulaire Keycloak. Le guide actuel est [soutenance-communications.md](soutenance-communications.md). Les étapes ci-dessous décrivent l’ancien parcours ; pour les contrats UUID/sub actuels, utiliser le guide et GET `/api/platform/scenarios`.

# Un Swagger pour toute l’application

Ouvrir **http://localhost:8080/swagger-ui.html**. La page redirige vers l’interface
Swagger de la Gateway. Sélectionner **Application complète** en haut : les sept
MS sont réunis, avec leurs schémas et opérations réels (77 opérations au moment
de la vérification). Les vues MS1 à MS7 restent disponibles dans le sélecteur.

## Connexion

Authorize → **Keycloak**. Client ID `challengehub-swagger` (prérempli), secret
vide, scope openid. PKCE est activé. Ne pas saisir le username dans client_id.

| Compte | Mot de passe dans infrastructure/.env | Utilisation |
| --- | --- | --- |
| `organisateur-demo` | `DEMO_ORGANISATEUR_PASSWORD` | Écritures MS2/MS3, validation MS6, recrutement MS7 |
| `candidat-demo` | `DEMO_CANDIDAT_PASSWORD` | Soumission MS4 de son équipe, résultat propre et portfolio |
| `execution-demo` | `MS5_SWAGGER_DEMO_PASSWORD` | Évaluations MS5, publication RabbitMQ et lectures de diagnostic |

Un token dure cinq minutes. En cas de 401 : Authorize → Logout → Authorize.
Pour changer de compte, faire la même opération ; la connexion est redemandée.
Si un ancien jeton est saisi dans BearerJWT, le déconnecter aussi pour éviter de
l’envoyer à la place du nouveau token OAuth.

Le client global est public, sans secret ni compte de service,
`fullScopeAllowed=false`. Il n’émet que les rôles PARTICIPANT, ORGANISATEUR et
EXECUTION_OPERATOR **déjà détenus par l’utilisateur**. Aucun rôle utilisateur n’a
été ajouté. ADMIN et les rôles internes MS4/MS5/MS6 ne sont pas émis par ce client.
Seules les audiences MS2/MS3/MS5/MS6/MS7, effectivement requises par leurs
validateurs, sont ajoutées ; MS1/MS4 utilisent leurs contrôles existants.

## Où trouver toutes les étapes et tous les JSON

Déplier **00 · Parcours et infrastructure**, puis exécuter :

- `GET /api/platform/scenarios` : tests par MS, JSON de création, ordre des étapes,
  compte à utiliser, communications déclenchées et vérifications dans les bases.
- `GET /api/platform/services` : les sept services connus d’Eureka et le nombre
  d’instances UP. La présence au registre ne remplace pas un test HTTP.
- `GET /api/platform/health/{service}` : choisir ms1 à ms7 pour contrôler sa réponse.

La lecture du catalogue n’exécute aucun scénario. Pour les écritures, remplacer
chaque variable `$hackathonId`, `$problemeId`, `$equipeId`, `$soumissionId` par
l’identifiant réellement reçu. Ces variables ne sont pas remplacées automatiquement.
Ne pas envoyer une chaîne d’exemple comme identifiant de soumission.

## Démonstration complète déjà enregistrée

[Identifiants du test réel](demo-swagger-global.json) : hackathon **8**, problème
**5**, équipe **2**, soumission MS4 **6b27852844637c4975e31e4d**.
Le classement est validé : **150 points, rang 1**.
La candidature **6b27854c14f2ea6f1bfdbcea** est CONTACTE.

| Section | Appel de vérification | Compte |
| --- | --- | --- |
| MS1 | `GET /api/utilisateurs/06d7c88b-c339-4163-a479-a1489769307b` | Compte connecté |
| MS2 | `GET /api/hackathons/8`, `/api/equipes/2/membres`, `/api/inscriptions?equipeId=2` | Compte connecté |
| MS3 | `GET /api/problemes/5`, `/api/problemes/5/exemples` | Compte connecté |
| MS4 | `GET /api/soumissions/6b27852844637c4975e31e4d` | candidat-demo |
| MS5 | `GET /api/executions/6b27852844637c4975e31e4d` et notifications filtrées par ce soumissionId | execution-demo ou lecture propriétaire |
| MS6 | `GET /api/classements/scores?hackathonId=8`, `GET /api/classements/8` | organisateur-demo |
| MS7 | `GET /api/portfolios?hackathonId=8`, `GET /api/recrutements/historique?hackathonId=8` | organisateur-demo |

Les données proviennent de PostgreSQL (MS1/MS2/MS3/MS6), MongoDB (MS4/MS7) et
MySQL (MS5). Une tentative moins bonne ne remplace pas la meilleure soumission
MS6. MS7 reçoit les participations après la validation du classement.

## Communications testées par le nouveau parcours

1. MS2 consulte MS1 pour ajouter le candidat existant à l’équipe.
2. MS3 vérifie le hackathon et l’organisateur dans MS2 par OpenFeign/Eureka.
3. MS4 vérifie MS2/MS3, écrit la soumission MongoDB, puis déclenche MS5.
4. MS5 lit MS4/MS3 via Feign, exécute en runner Docker, conserve les résultats,
   notifie le statut MS4 et transmet le score à MS6. Une notification est publiée
   sur RabbitMQ ; les tests cachés restent masqués dans les résultats.
5. MS6 lit les points MS3, conserve le meilleur score, vérifie clôture/équipe/
   inscription/membres dans MS2 et transmet les participations à MS7 avec JWT MS6.
6. MS7 interroge MS6 pour top/résolveurs, lit MS1 pour le contact puis envoie à
   SMTP local. La candidature passe de PRESELECTIONNE à CONTACTE.

Le code MS4 n’a pas été modifié. Le test est passé par la même Gateway que ce Swagger.

## Routes internes

Les opérations préfixées **Interne ·** sont documentées, mais la Gateway les
refuse volontairement avec 403. Elles ne deviennent pas publiques parce qu’elles
figurent dans Swagger. Utiliser les flux ci-dessus pour vérifier leurs effets :

- Statut MS4 : lire la soumission après l’exécution.
- POST score MS6 : utiliser une exécution MS5 et lire le meilleur score MS6.
- POST participation MS7 : valider le classement MS6 puis lire le portfolio.
- Tests cachés MS3 : consommés par MS5 ; lecture manuelle uniquement sur le
  Swagger natif MS3 avec les droits autorisés.
- POST direct MS5 : Swagger natif MS5 avec les droits existants ; le flux public
  RabbitMQ `POST /api/executions/requests` reste testable depuis la Gateway.

Les chemins automatiques de découverte `/nom-du-service/**` sont désactivés.
Le routage `lb://` explicite continue d’utiliser Eureka. Cela évite de contourner
les règles internes par un préfixe de service.

RabbitMQ : http://localhost:15672. Mailpit : http://localhost:8025.
Le SMTP du test est une capture locale : aucun email externe n’a été envoyé.

## Contrôles reproductibles

```sh
python3 infrastructure/api-gateway/tests/check_catalog.py
```

Ce contrôle lit seulement la documentation : sept MS présents, opérations uniques,
références de schémas valides, routes internes identifiées et Swagger MS4 disponible.
Les échanges authentifiés et le parcours complet ont aussi été vérifiés sur les
services Docker réels avec les trois comptes à rôles restreints.
