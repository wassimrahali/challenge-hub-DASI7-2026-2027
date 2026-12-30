# ChallengeHub - Guide complet de demonstration

Version preparee depuis le code et les schemas Swagger locaux. Les identifiants retournes par vos appels font foi. Les scenarios proposes ne sont pas annonces comme executes : les controles techniques effectivement relances sont listes a la fin.

## 1. Decisions retenues

**Solo = equipe d'une personne.** Le participant cree une equipe ; il en devient le premier membre et le chef. Il peut rester seul ou inviter d'autres personnes. Le chef inscrit l'equipe et reste le seul autorise a soumettre le code pour elle. Pas de seconde route « inscription solo » : meme contrat, memes regles de classement. Inviter et faire accepter les membres avant l'inscription evite de changer la composition pendant la competition. Le code actuel ne garantit pas un gel complet des invitations apres inscription ; ne pas presenter cette garantie au professeur.

**Verdict : conserver TIMEOUT.** C'est le nom expose et stocke actuellement. Il correspond a TIME_LIMIT_EXCEEDED dans le cahier. Le renommer maintenant imposerait une migration de la base MySQL et des clients. Les statuts individuels restent PASSED, WRONG_ANSWER, TIMEOUT, RUNTIME_ERROR, MEMORY_LIMIT et COMPILATION_ERROR. MEMORY_LIMIT donne actuellement RUNTIME_ERROR au niveau global. Cette decision est une compatibilite explicite, pas une nouvelle fonctionnalite.

**Validation finale par scenario reel.** Pas de nouvelle campagne CI simulee exigee pour cette presentation. La reussite du parcours complet est a constater avec les nouveaux IDs. Les secrets requis sont configures localement ; aucun secret n'est reproduit dans ce document.

## 2. Les liens et le role de chaque outil

| Outil | Adresse | Utilite |
|---|---|---|
| Swagger complet | http://localhost:8080/webjars/swagger-ui/index.html?urls.primaryName=Application%20compl%C3%A8te | Toutes les operations via Gateway |
| Swagger validation | http://localhost:8080/webjars/swagger-ui/index.html?urls.primaryName=Validation%20-%20Communications | Parcours court de preuves |
| Eureka | http://localhost:8761 | Instances enregistrees et UP ; pas une preuve d'appel metier |
| Keycloak administration | http://localhost:8180/admin/ | Realm master pour admin technique, challengehub pour les comptes applicatifs |
| RabbitMQ | http://localhost:15672/#/queues | Messages Ready, consommateurs, livraison et ack |
| Mailpit | http://localhost:8025 | Emails SMTP du recrutement |
| Config Server | http://localhost:8888/actuator/health | Disponibilite de la configuration ; ne pas projeter ses reponses contenant une configuration sensible |
| MS5 Swagger natif | http://localhost:8085/docs | Appels directs MS5 autorises |
| MS6 Swagger natif | http://localhost:8086/docs | Appels directs MS6 autorises |

MS1/2/3/4/7 ont leur Swagger natif sur http://localhost:PORT/swagger-ui/index.html (ports 8081, 8082, 8083, 8084, 8087). Le point d'entree recommande reste le Swagger complet sur 8080. Un schema natif peut n'offrir que Bearer : il attend un access_token, jamais le mot de passe.

**OpenFeign n'a pas d'interface graphique propre.** C'est une bibliotheque Java pour les appels HTTP synchrones. MS5 possede une API Python et un worker Java execution-feign. La ligne ---> montre la requete ; la ligne <--- montre la reponse et sa duree. NestJS MS6 utilise fetch, pas OpenFeign.

## 3. Services, ports et stockage

| Module | Technologie / port | Stockage / responsabilite |
|---|---|---|
| MS1 user-service | Java 17 Spring / 8081 | PostgreSQL user_db : profils, entreprise et validation |
| MS2 hackathon-service | Java 17 Spring / 8082 | PostgreSQL hackathon_db : hackathons, equipes, invitations, inscriptions |
| MS3 probleme-service | Java 17 Spring / 8083 | PostgreSQL probleme_db : problemes, points, tests visibles et caches |
| MS4 soumission-service | Java 17 Spring / 8084 | MongoDB soumission_db : code et statut des soumissions |
| MS5 execution-service | Python FastAPI / 8085 | MySQL execution_db : execution, resultats, reprises et notifications |
| MS5 execution-feign | Java / 8080 interne ; 8088 en mode local | Client HTTP interservices du service d'execution |
| MS6 classement-service | Node / 8086 | PostgreSQL classement_db : meilleurs scores, rangs, outbox |
| MS7 talent-service | Java 17 Spring / 8087 | MongoDB : portfolios, candidatures et reprises email |
| Gateway / Eureka / Config | 8080 / 8761 / 8888 | Routage, annuaire et configuration |

Les bases n'appellent pas les autres microservices. Les services s'appellent par leurs APIs. Les 18 conteneurs usuels comprennent les 7 MS, le worker Feign, la Gateway, Eureka, Config, Keycloak et sa base, les 3 moteurs de bases metier, RabbitMQ et Mailpit. Le runner MS5 est un conteneur jetable par execution ; le groupe Compose n'est pas un conteneur global supplementaire.

## 4. Comprendre les quatre formes de securite

| Mecanisme | Usage | Creation / duree |
|---|---|---|
| JWT utilisateur | Swagger, role et propriete ; Authorization: Bearer | Keycloak apres login PKCE ; expire, se reconnecter |
| JWT de service | MS4, MS5 Feign, MS6, MS7 vers une API protegee | Keycloak client_credentials ; obtenu et renouvele automatiquement |
| Secret interne partage | MS5 vers son worker, MS4 ou MS6 | Valeur aleatoire generee une fois, partagee via .env ; pas un JWT |
| Identifiants du broker | Publication / consommation RabbitMQ | Utilisateur challengehub + RABBITMQ_PASSWORD ; pas de JWT HTTP |

**Non, tous les appels REST n'ont pas un internal token.** Certaines lectures sont publiques en direct sur le service, d'autres exigent un JWT utilisateur ou un JWT de service. La Gateway peut exiger un JWT alors que la lecture native cible est publique. Une audience indique le service destinataire du JWT ; un role indique les permissions. Avoir la bonne audience ne remplace pas le bon role, et avoir le role ORGANISATEUR ne rend pas proprietaire de tous les hackathons.

Identites a distinguer : sub = identifiant Keycloak du compte ; ms1_user_id = UUID metier MS1 ; H/P/T = IDs numeriques hackathon/probleme/equipe ; S = ID texte de soumission. Ne pas remplacer un UUID MS1 par le sub. Les anciens user_id numeriques ne sont pas la nouvelle identite de reference.

## 5. Matrice des communications synchrones

Les appels ci-dessous utilisent HTTP REST et attendent une reponse. Les appels OpenFeign se reconnaissent dans les sources @FeignClient et dans les logs BASIC.

| Source -> cible | Methode / ressource | Client et authentification |
|---|---|---|
| MS2 -> MS1 | GET /api/utilisateurs/{uuid} lors d'invitation et controles utilisateur | OpenFeign ; JWT de l'utilisateur relaie explicitement, audience user-service |
| MS3 -> MS2 | GET /api/hackathons/{H}, controle de proprietaire pour ecrire probleme/tests | OpenFeign ; lecture native publique, sans internal token ; MS3 compare le sub appelant a organisateurSub |
| MS4 -> MS2 | GET /api/hackathons/{H}, /api/inscriptions?equipeId=T&hackathonId=H, /api/equipes/{T} et /api/equipes/{T}/membres | OpenFeign ; JWT client ms4-execution-client, role MS4, audience hackathon-service ; les membres/inscriptions sont proteges |
| MS4 -> MS3 | GET /api/problemes/{P} | OpenFeign ; lecture native publique, sans secret interne |
| MS4 -> MS5 | POST /api/executions en mode rest, GET /api/executions/meilleures?problemeId=P | OpenFeign ; JWT ms4-execution-client, role MS4, audience execution-service |
| MS5 Python -> worker Feign | GET/PATCH/POST des routes du worker /api/... | HTTP Python ; X-MS5-Internal-Token = MS5_FEIGN_INTERNAL_TOKEN ; worker non expose dans le mode Docker normal |
| MS5 Feign -> MS4 | GET /api/soumissions/{S}, PATCH /api/soumissions/{S}/statut | OpenFeign ; X-Internal-Token = SOUMISSION_INTERNAL_TOKEN ; MS4 accepte aussi le nom X-MS5-Internal-Token pour ce meme secret MS4/MS5 |
| MS5 Feign -> MS3 | GET /api/problemes/{P}, /api/problemes/{P}/cas-tests | OpenFeign ; JWT execution-feign, role MS5, audience probleme-service ; requis pour les tests caches |
| MS5 Feign -> MS6 | POST /api/classements/scores | OpenFeign ; X-Internal-Token = CLASSEMENT_INTERNAL_TOKEN ; MS6 accepte aussi un JWT MS5/ADMIN en direct |
| MS5 Feign -> MS2 | GET /api/hackathons/{H} | OpenFeign ; lecture native publique |
| MS5 Feign -> MS6 | GET /api/classements/{H} | OpenFeign ; lecture native publique ; le client ajoute aussi le jeton CLASSEMENT_INTERNAL_TOKEN, non requis pour cette lecture |
| MS6 -> MS3 | GET /api/problemes/{P} pour points et hackathon | HTTP fetch ; lecture native publique, sans token interne |
| MS6 -> MS2 | GET hackathon, equipe, inscription, membres pendant validation | HTTP fetch ; JWT classement-service, role MS6, audience hackathon-service ; verifie aussi le JWT organisateur et le proprietaire avant validation |
| MS6 -> MS7 | POST /api/portfolios/participations, livraison differee par outbox | HTTP fetch ; JWT classement-service, role MS6, audience talent-service |
| MS7 -> MS6 | GET /api/classements/{H}, /api/classements/{H}/resolveurs?problemeId=P | OpenFeign ; lectures natives publiques, sans internal token ; l'entree recrutement MS7 est protegee |
| MS7 -> MS1 | GET /api/utilisateurs/{PART_UUID}, contact du candidat | OpenFeign ; JWT talent-ms1, audience user-service ; pas besoin de role ADMIN pour lire un profil par ID |
| MS7 -> Mailpit | Envoi email | SMTP port 1025, sans authentification en developpement ; pas RabbitMQ |
| Tous -> Eureka / Config / Keycloak | Registre, configuration, token ou JWKS | Infrastructure ; distinct des appels metier et des secrets X-Internal-Token |

Sans worker Feign, MS5 peut utiliser ses clients HTTP Python directement. La demonstration standard conserve le worker Feign pour montrer les traces Java. Ne pas vider FEIGN_URL pour la soutenance : les tests caches necessitent alors une autre configuration valide d'access token MS3.

## 6. Matrice asynchrone et files RabbitMQ

| Producteur -> destinataire | Exchange / routing / queue | Preuve attendue |
|---|---|---|
| MS4 -> MS5 | direct challengehub.submissions ; submission.created ; execution.requests | Message portant soumissionId=S, puis consommation par MS5 |
| MS5 -> abonnes de notification | topic challengehub.executions ; execution.completed ou execution.failed ; execution.notifications / execution.failed | Meme S et resultat ; publication confirmee, pas necessairement un consommateur externe |
| MS3 -> evenements problemes | challengehub.problems ; problemes.events | Evenements conserves ; ne pas pretendre que MS5 consomme cette file : MS5 lit les tests par HTTP |
| MS6 -> evenements classement | classements.events, types score.updated et classement.validated | Publication reprise par outbox PostgreSQL ; ne pas confondre avec la livraison du portfolio |

MS6 -> MS7 est asynchrone du point de vue metier : la validation enregistre une outbox et un planificateur la livre plus tard. Le transport de cette livraison est HTTP avec JWT, pas une consommation de classements.events par MS7 dans la configuration actuelle. Mailpit recoit un email SMTP, pas un message RabbitMQ.

## 7. Demarrer le projet avec Docker

Prerequis : Docker Desktop actif, infrastructure/.env existant, ports libres. Executer depuis la racine du depot. Ne pas recopier .env.example sur un .env deja configure. Ne pas executer down -v : cela supprimerait les donnees des comptes et des demonstrations.

```bash
docker compose -f infrastructure/docker-compose.yml --profile services up -d
docker compose -f infrastructure/docker-compose.yml --profile services ps
```

Apres modification du code :

```bash
docker compose -f infrastructure/docker-compose.yml --profile services up -d --build
```

Construire aussi le runner si absent :

```bash
docker build -t challengehub-ms5-runner:local backend/ms5-execution/runner
```

Verifier Eureka UP, puis ouvrir Swagger. Laisser les services finir leur demarrage ; une reponse 503 juste apres reprise peut provenir de l'annuaire non rafraichi. Consulter les logs du service cible avant de modifier les permissions.

```bash
docker compose -f infrastructure/docker-compose.yml logs -f --since 1m execution-feign probleme-service talent-service
```

Arreter tout le projet sans effacer les donnees :

```bash
docker compose -f infrastructure/docker-compose.yml --profile services stop
```

## 8. Demarrer chaque MS seul dans Docker

Compose demarre aussi les dependances declarees. Les dependances metier appelees pendant une action doivent egalement etre actives : lancer seulement MS7 ne suffit pas a tester un recrutement MS7 -> MS1/MS6.

```bash
docker compose -f infrastructure/docker-compose.yml --profile services up -d user-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d hackathon-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d probleme-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d soumission-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d execution-feign execution-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d classement-service
docker compose -f infrastructure/docker-compose.yml --profile services up -d talent-service
```

Pour recompiler un seul MS, ajouter --build. Pour l'arreter, utiliser stop NOM_SERVICE. Pour lire son journal : logs -f --tail 100 NOM_SERVICE. Pour un simple redemarrage avec la meme configuration : restart NOM_SERVICE. Apres changement de .env : up -d NOM_SERVICE, car restart seul ne recharge pas les variables.

## 9. Swagger : login et changement de compte

Dans Swagger complet : Authorize -> Keycloak, client_id = challengehub-swagger, client_secret vide, cocher openid, puis Authorize. Sur la page suivante seulement, saisir username et password. Le champ client_id n'est jamais candidat-demo ni admin-validation.

Comptes : admin-validation (ADMIN applicatif), organisateur-houssein ou un nouvel organisateur, participant-prof (PARTICIPANT), invite-prof (PARTICIPANT, option equipe), execution-demo (EXECUTION_OPERATOR). Changer de compte : Logout dans Authorize, puis nouvelle connexion. Le compte admin du realm master administre Keycloak ; il n'est pas automatiquement un utilisateur applicatif challengehub.

Erreur Client not found : verifier client_id et realm. Erreur Missing dot delimiter : un mot de passe a ete colle a la place d'un JWT. HTTP 401 : absence, expiration ou invalidite du token. HTTP 403 : authentification reconnue mais permission insuffisante, mauvais proprietaire ou route interne interdite.

## 10. Administrateur : profils et comptes

L'inscription MS1 est publique. Elle cree un profil dans PostgreSQL, pas automatiquement un compte Keycloak. L'administrateur supervise ensuite les comptes et valide l'entreprise. Utiliser des emails uniques a chaque nouvelle demonstration.

POST /api/utilisateurs/inscription - organisateur :

```json
{
  "nom": "Organisateur Prof",
  "email": "org.prof.2026@example.test",
  "role": "ORGANISATEUR",
  "nomEntreprise": "Tech Solutions",
  "secteur": "Informatique",
  "siteWeb": "https://example.com"
}
```

Conserver l'UUID retourne comme ORG_UUID. Creer ensuite un participant :

```json
{
  "nom": "Participant Prof",
  "email": "participant.prof.2026@example.test",
  "role": "PARTICIPANT",
  "ecole": "ESPRIT",
  "githubUrl": "https://github.com/participant-prof",
  "bio": "Participant au challenge addition"
}
```

Conserver PART_UUID. Option equipe : creer un troisieme profil de role PARTICIPANT avec un autre email, conserver INVITE_UUID.

Keycloak : console admin -> realm challengehub -> Users -> Add user. Pour chaque profil, username propre, meme email, Enabled ON, Credentials -> Set/Reset password -> Temporary OFF. Details -> ms1_user_id = UUID MS1 retourne -> Save. user_id legacy peut rester vide. Role mapping -> Assign role -> Filter by realm roles -> ORGANISATEUR ou PARTICIPANT.

Pour admin-validation : attribuer le realm role ADMIN. Dans Clients -> challengehub-swagger -> Client scopes -> challengehub-swagger-dedicated -> Scope, autoriser ADMIN en gardant Full scope allowed OFF. Les autres roles metier doivent aussi y etre presents. Se reconnecter pour obtenir un nouveau token. Ne pas attribuer ADMIN aux participants.

Connexion Swagger admin-validation : GET /api/utilisateurs doit reussir. Puis PATCH /api/entreprises/ORG_UUID/validation, sans body. L'organisateur existant organisateur-houssein etait lie a fa8af8bf-4e4c-4b12-9ba8-536d356a370e ; verifier son etat courant plutot que supposer que la validation a deja ete executee.

## 11. Feuille des identifiants

| Symbole | A copier depuis | Type |
|---|---|---|
| ORG_UUID / PART_UUID / INVITE_UUID | Inscription MS1 | UUID texte |
| H | Creation hackathon | Nombre |
| P | Creation probleme | Nombre |
| T | Creation equipe | Nombre |
| I | Creation invitation | Nombre |
| S | Creation soumission | Texte |
| C | Creation candidature | Texte |

Dans les exemples suivants, 101 = H, 102 = P, 103 = T. Remplacer ces nombres par les vrais IDs sans guillemets. Les placeholders ORG_UUID et PART_UUID doivent etre remplaces dans les chaines. Choisir une dateDebut future par rapport au jour de demonstration. Le parcours utilise les transitions explicites de statut ; il ne repose pas sur l'attente de cette date.

## 12. Organisateur : hackathon et probleme

Avec le compte organisateur correspondant a ORG_UUID, POST /api/hackathons :

```json
{
  "titre": "Challenge Addition - Soutenance",
  "description": "Addition Python, execution et classement",
  "organisateurId": "ORG_UUID",
  "dateDebut": "2027-01-15T09:00:00",
  "dureeHeures": 24,
  "tailleMaxEquipe": 3,
  "prix": 1000
}
```

Attendu 201, conserver H. POST /api/problemes :

```json
{
  "titre": "Addition de deux entiers",
  "description": "Lire deux entiers sur une ligne et afficher leur somme.",
  "difficulte": "FACILE",
  "points": 200,
  "langagesAcceptes": ["PYTHON", "JAVA"],
  "limiteTempsMs": 2000,
  "limiteMemoireMo": 256,
  "hackathonId": 101
}
```

Attendu 201, conserver P. Preuve : MS3 appelle MS2 pour verifier le proprietaire. Puis POST /api/problemes/P/tests deux fois :

```json
{"entree":"2 3","sortieAttendue":"5","poids":1,"visible":true}
```

```json
{"entree":"17 25","sortieAttendue":"42","poids":3,"visible":false}
```

GET /api/problemes/P/exemples expose seulement le test visible. Ne pas confondre POST /tests (ajout autorise a l'organisateur proprietaire) et GET /tests (lecture de tous les tests bloquee par la Gateway).

PATCH /api/hackathons/H/statut :

```json
{"statut":"INSCRIPTIONS_OUVERTES"}
```

## 13. Participant : solo ou equipe, puis inscription

Avec participant-prof, POST /api/equipes :

```json
{"nom":"Code Warriors Prof"}
```

Attendu 201 ; conserver T. La reponse contient le chef et le premier membre : c'est le mode solo. L'etape suivante d'invitation est facultative. Pour demontrer aussi MS2 -> MS1, la realiser avant inscription.

Avec le chef, POST /api/equipes/T/invitations :

```json
{"utilisateurId":"INVITE_UUID"}
```

Conserver I. Avec invite-prof, POST /api/equipes/T/invitations/I/accepter, sans body. Reponse attendue 200. Un autre compte ne peut pas accepter cette invitation. Le chef reste participant-prof meme apres cet ajout.

Avec le chef, POST /api/inscriptions :

```json
{"equipeId":103,"hackathonId":101}
```

Attendu 201. Refaire la meme inscription doit echouer avec 409. Le nombre de membres doit rester inferieur ou egal a tailleMaxEquipe.

Avec l'organisateur, PATCH /api/hackathons/H/statut :

```json
{"statut":"EN_COURS"}
```

Avec le participant, GET /api/problemes/hackathon/H puis GET /api/problemes/P/exemples. Il peut maintenant resoudre le probleme.

## 14. Montrer le message RabbitMQ avant traitement

Charger Swagger pendant que tous les services tournent, ouvrir le terminal Feign et la page RabbitMQ. Stopper uniquement le consommateur MS5, pas MS4 ni RabbitMQ :

```bash
docker compose -f infrastructure/docker-compose.yml stop execution-service
```

Avec le participant chef, POST /api/soumissions :

```json
{
  "hackathonId":101,
  "problemeId":102,
  "equipeId":103,
  "langage":"PYTHON",
  "code":"a,b=map(int,input().split())\nprint(a+b)"
}
```

Attendu 202 ; conserver S. MS4 verifie hackathon, inscription, chef et probleme, persiste dans MongoDB puis publie. Il ne faut pas lancer en plus POST /api/executions/requests pour cette meme soumission.

RabbitMQ -> execution.requests : Ready >= 1 et Consumers = 0. Get messages avec requeue active ; montrer soumissionId = S. Sans requeue on risque de retirer la demande avant MS5. Ne pas purger. Ne pas recharger le catalogue Swagger pendant que MS5 est arrete.

Toujours reprendre MS5, meme si la demonstration est interrompue :

```bash
docker compose -f infrastructure/docker-compose.yml start execution-service
```

Montrer Consumers = 1, livraison et ack, puis le resultat. Une queue vide avec un consommateur actif est normale : le message peut etre traite tres vite.

## 15. Montrer Feign, le score et les statuts

Avec execution-demo : GET /api/executions/S. Attendre TERMINEE, verdict ACCEPTED, pourcentage 100, scoreTransmis true. Dans les traces, suivre la lecture MS4, les tests MS3 et le POST score MS6. Une reponse 202 prouve l'acceptation initiale, pas encore la fin de l'execution.

GET /api/executions/communications/notifications?soumissionId=S : verifier les reprises et publications associees. RabbitMQ execution.notifications : retrouver le meme S et execution.completed avec requeue. envoyee=true confirme la publication ; ne prouve pas la lecture par un abonne externe.

Avec le participant chef : GET /api/soumissions/S -> EXÉCUTÉE. Avec organisateur : GET /api/classements/H et GET /api/classements/scores?hackathonId=H&equipeId=T. Avec tous les tests reussis d'un probleme a 200 points, attendre 200 points. MS6 garde le meilleur pourcentage par equipe/probleme ; une tentative egale ou inferieure ne remplace pas la meilleure ligne.

Test synchrone complementaire, avec execution-demo : GET /api/executions/communications/hackathons/H et GET /api/executions/communications/hackathons/H/classement. Les logs montrent MS5 -> MS2 et MS5 -> MS6. Pour tester MS4 -> MS5 en lecture : avec l'organisateur proprietaire, GET /api/soumissions/meilleures?problemeId=P.

Option verdict avant cloture : soumettre print(0) -> WRONG_ANSWER ; boucle infinie -> TIMEOUT ; Python invalide -> erreur d'execution/compilation selon runner. Ne pas promettre COMPILATION_ERROR pour toute erreur Python. Le score acquis a 100 % ne baisse pas avec une nouvelle tentative moins bonne.

## 16. Classement valide, portfolio et recrutement

Avec organisateur, apres livraison du score : PATCH /api/hackathons/H/statut :

```json
{"statut":"CLOTURE"}
```

Puis POST /api/classements/H/validation, sans body. Le service verifie la cloture, la propriete, l'equipe, son inscription et ses membres, fige le classement et programme les participations dans l'outbox. Ne plus soumettre a H ensuite. Ne pas appeler manuellement POST /api/portfolios/participations via Gateway : c'est interne.

Avec participant : GET /api/portfolios/PART_UUID. Attendre la participation H. PATCH /api/portfolios/PART_UUID/visibilite :

```json
{"visible":true}
```

Avec organisateur : GET /api/recrutements/candidats?hackathonId=H&top=1&problemeId=P. Les filtres top et problemeId declenchent MS7 -> MS6 par OpenFeign. Puis POST /api/recrutements :

```json
{"entrepriseId":"ORG_UUID","userId":"PART_UUID","hackathonId":101}
```

Attendu 201 ; conserver C. GET /api/recrutements/C jusqu'a CONTACTE avec dateContact. Montrer dans les logs UtilisateurClient -> MS1 -> HTTP 200, puis l'email dans Mailpit. Le planificateur peut retenter l'envoi : laisser un delai avant de conclure a une panne.

## 17. Les echecs a montrer au professeur

| Action | Resultat attendu / explication |
|---|---|
| Sans login : GET /api/executions | 401 : JWT absent |
| Avec participant : GET /api/utilisateurs | 403 : liste reservee ADMIN |
| Avec participant : POST /api/executions/evaluate/P, body valide | 403 : role operateur requis |
| Avec membre invite : POST /api/soumissions pour T | 403 : seul le chef soumet, meme si le membre appartient a T |
| Avec autre compte : accepter invitation I | 403 : email destinataire different |
| Avec chef : refaire inscription T/H | 409 : deja inscrit |
| Avec autre organisateur : modifier le probleme de H | 403 : pas le proprietaire |
| Avec token valide : GET /api/problemes/P/tests via Gateway | 403 : lecture cachee interne bloquee |
| Avec token valide : GET /api/executions/meilleures via Gateway | 403 : lecture interne MS4 bloquee |
| Avec token valide : POST /api/classements/scores via Gateway | 403 : injection directe de scores interdite |
| Avec token valide : PATCH /api/soumissions/S/statut via Gateway | 403 : callback interne interdit |
| Avec token valide : POST /api/portfolios/participations via Gateway | 403 : alimentation reservee aux services |
| Direct MS5 meilleures avec JWT MS4 valide | 200 : compte de service autorise |
| Direct MS5 meilleures sans JWT | 401 : service natif egalement protege |
| Apres cloture : nouvelle soumission sur H | Refus metier ; lire le code/reponse renvoye, ne pas annoncer un code unique pour tous les conflits possibles |

Un refus attendu est une preuve de securite, pas une anomalie a contourner. Ne pas donner ADMIN au participant pour transformer un 403 en 200.

## 18. Comment obtenir et utiliser les tokens

Usage normal : Swagger cree le JWT utilisateur apres login PKCE. Les services obtiennent seuls leurs JWT avec client_credentials. Ne pas generer un token utilisateur avec un client de service pour simuler le participant.

Exemple manuel de token service MS4, depuis le terminal local : charger d'abord uniquement les valeurs necessaires depuis le .env local dans votre environnement. Ne pas les projeter. La commande suivante suppose MS4_EXECUTION_CLIENT_SECRET defini.

```bash
python3 infrastructure/scripts/run-local.py ms4 --env-only
set -a
. infrastructure/.env.local.ms4
set +a

TOKEN=$(curl -fsS -X POST \
  http://localhost:8180/realms/challengehub/protocol/openid-connect/token \
  --data-urlencode 'grant_type=client_credentials' \
  --data-urlencode 'client_id=ms4-execution-client' \
  --data-urlencode "client_secret=$MS4_EXECUTION_CLIENT_SECRET" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')

curl -i 'http://localhost:8085/api/executions/meilleures?problemeId=102' \
  -H "Authorization: Bearer $TOKEN"
unset TOKEN
```

Remplacer 102 par P. Ce token doit permettre le direct MS5 mais pas contourner la Gateway. Le script de verification check_internal_access.py effectue deja ce controle sans afficher le secret ou le token.

| Client | Variable secret | Role / audiences utiles |
|---|---|---|
| ms4-execution-client | MS4_EXECUTION_CLIENT_SECRET | MS4 ; execution-service et hackathon-service |
| execution-feign | MS5_MS3_CLIENT_SECRET | MS5 ; probleme-service |
| classement-service | MS6_CLIENT_SECRET | MS6 ; hackathon-service et talent-service |
| talent-ms1 | MS7_MS1_CLIENT_SECRET | user-service ; lecture authentifiee sans role ADMIN |

Les jetons partages ne viennent pas du endpoint Keycloak : SOUMISSION_INTERNAL_TOKEN, MS5_FEIGN_INTERNAL_TOKEN et CLASSEMENT_INTERNAL_TOKEN sont trois secrets distincts. Ils sont deja fournis par Compose aux bonnes paires. Les regenerer pendant la soutenance casserait les connexions tant que tous les partenaires n'ont pas ete recrees.

Pour lire les valeurs sans les saisir en clair dans le rapport, ouvrir uniquement les variables necessaires de infrastructure/.env dans votre editeur, ou charger le fichier local genere par le lanceur de la section suivante. Ne pas coller un secret interne dans le champ Bearer de Swagger.

## 19. Lancer un MS hors Docker : terminal ou IntelliJ

Mode recommande pour debug : infrastructure et autres MS dans Docker, UN MS a la fois sur la machine. Il faut publier les ports des bases : Compose normal ne les expose pas tous. Un override local est fourni, lie a 127.0.0.1.

```bash
docker compose -f infrastructure/docker-compose.yml \
  -f infrastructure/docker-compose.local.yml --profile services \
  up -d postgres mongo mysql mailpit execution-feign
```

Cet override ajoute PostgreSQL 5432, MongoDB 27017, MySQL 3306, SMTP 1025 et le worker Feign 8088. Keycloak 8180, Eureka 8761, Config 8888 et Gateway 8080 restent ceux de la stack Docker. Si un autre logiciel occupe ces ports, l'arreter ou adapter les ports et le lanceur ensemble.

Arreter le conteneur du MS que vous voulez debugger avant de lancer le processus local. Exemple MS3 :

```bash
docker compose -f infrastructure/docker-compose.yml stop probleme-service
python3 infrastructure/scripts/run-local.py ms3
```

Le lanceur lit la configuration Compose et les secrets existants sans les afficher, remplace les adresses Docker par localhost, definit les URLs Feign pour la machine et enregistre l'instance locale sous host.docker.internal pour que la Gateway Docker puisse la joindre sur macOS. Attendre le rafraichissement d'Eureka ; attendre la disparition d'une instance obsolete avant de conclure que le code est en panne. Ce mode utilise le reseau Docker Desktop macOS ; ce n'est pas une recette universelle Linux.

| Module | Conteneur a stopper | Commande locale depuis la racine |
|---|---|---|
| MS1 | user-service | python3 infrastructure/scripts/run-local.py ms1 |
| MS2 | hackathon-service | python3 infrastructure/scripts/run-local.py ms2 |
| MS3 | probleme-service | python3 infrastructure/scripts/run-local.py ms3 |
| MS4 | soumission-service | python3 infrastructure/scripts/run-local.py ms4 |
| MS5 | execution-service | python3 infrastructure/scripts/run-local.py ms5 |
| MS6 | classement-service | python3 infrastructure/scripts/run-local.py ms6 |
| MS7 | talent-service | python3 infrastructure/scripts/run-local.py ms7 |

Java : JDK 17 et Maven requis. Le lanceur execute mvn spring-boot:run dans le bon module. Python : creer backend/ms5-execution/.venv avec Python 3.11, installer requirements.txt, puis utiliser le lanceur ; celui-ci execute alembic upgrade head avant uvicorn. Docker Desktop et l'image runner restent necessaires pour evaluer du code. Node : installer les dependances avec npm install dans backend/ms6-classement ; le lanceur execute npm run build puis npm start.

```bash
python3.11 -m venv backend/ms5-execution/.venv
backend/ms5-execution/.venv/bin/python -m pip install -r backend/ms5-execution/requirements.txt
```

Dans IntelliJ : ouvrir le pom.xml du module Spring, importer Maven, choisir JDK 17, trouver la classe Application annotee SpringBootApplication et creer une configuration Spring Boot/Application. Le working directory est le dossier du module. Ne pas utiliser le profil dev qui contournerait la securite.

Generer le fichier local du service, par exemple MS3 :

```bash
python3 infrastructure/scripts/run-local.py ms3 --env-only
```

Le fichier infrastructure/.env.local.ms3 contient les variables exactes pour ce poste ; il est ignore par Git et protege en lecture locale. Dans Run/Debug Configuration -> Environment variables, charger ce fichier si la version d'IntelliJ propose les fichiers .env ; sinon reporter les paires cle/valeur dans la grille (retirer les quotes de shell externes). Si l'IDE n'a pas ce support, utiliser son terminal et le lanceur : la configuration reste identique. Le champ SPRING_APPLICATION_JSON est une seule valeur JSON, pas plusieurs variables.

Classes Java : UtilisateurApplication (MS1), HackathonApplication (MS2), ProblemeApplication (MS3), SoumissionApplication (MS4), TalentApplication (MS7). Utiliser la classe reelle du module si le nom differe. MS5 se lance avec une configuration Python uvicorn ; MS6 avec une configuration npm start apres build. Les editions IntelliJ sans support Python/Node peuvent utiliser le terminal integre.

Retour au mode Docker : Ctrl+C sur le processus local puis up -d NOM_SERVICE. Ne pas garder deux instances de developpement actives sur le meme port. Les fichiers .env.local.* peuvent etre regeneres apres tout changement de .env ; ne jamais les committer.

## 20. Plan oral de la soutenance

1. Montrer Eureka : les services sont UP. Expliquer Gateway et Keycloak.
2. Administrateur : profils MS1, liens UUID/Keycloak, roles et validation de l'entreprise.
3. Organisateur : hackathon, probleme, tests et ouverture des inscriptions. Montrer MS3 -> MS2.
4. Participant : equipe solo ; option invitation pour montrer MS2 -> MS1. Chef inscrit l'equipe.
5. Organisateur : EN_COURS. Participant chef soumet pendant que le consommateur est arrete.
6. RabbitMQ : meme S, Ready et Consumers. Relancer MS5.
7. Logs Feign : MS4, MS3, MS6 ; resultat MySQL, statut MongoDB et classement PostgreSQL.
8. Organisateur : meilleures solutions, cloture et validation. Outbox MS6 -> MS7.
9. Participant : portfolio et visibilite. Organisateur : filtre candidats, recrutement, MS7 -> MS1 et email.
10. Montrer trois refus : sans token 401, mauvais role 403, route interne Gateway 403.

Dire : « Synchrone : j'attends la reponse HTTP. Asynchrone : ma demande est conservee puis traitee plus tard. RabbitMQ transporte la demande d'execution ; l'outbox transporte aussi des actions differees, parfois par HTTP. Les autorisations se verifient a la Gateway et dans les services. »

## 21. Controles techniques et limites de validation

Controles effectivement relances pendant cette preparation : quatre tokens de service acceptes avec audience attendue ; lecture MS7 -> MS1 HTTP 200 ; jetons internes conformes a l'environnement ; lectures internes MS5 HTTP 200 en direct et HTTP 403 via Gateway ; catalogue Swagger 7 MS, 76 operations et 161 references ; parcours validation 24 operations. Les secrets requis sont non vides et sans placeholder CHANGE_ME.

Les 29 tests MS5 ont reussi lors de la correction precedente. Une alerte de deprecation Starlette/httpx demeure. Les nouvelles recettes de demarrage hors Docker sont fournies avec verification de configuration ; elles ne sont pas presentees comme sept lancements IntelliJ effectivement executes. Le scenario utilisateur complet doit etre realise avec vos nouveaux identifiants : il ne faut pas confondre ces lectures de verification avec un nouvel essai metier complet.

Scripts de controle, en lecture seule :

```bash
python3 infrastructure/api-gateway/tests/check_internal_access.py
python3 infrastructure/api-gateway/tests/check_catalog.py
python3 infrastructure/api-gateway/tests/check_validation.py
```

Les sources de verite sont les controles d'acces dans les services et les schemas OpenAPI actifs. L'annexe ci-apres inventorie toutes les operations exposees par le catalogue au moment de preparation, y compris les routes utilitaires et internes. Les codes 401/403 ajoutes par le catalogue sont transversaux ; toutes les erreurs metier ne sont pas detaillees dans chaque schema natif.




## Annexe A. Inventaire des endpoints actifs

Inventaire extrait du catalogue OpenAPI local : 76 operations, dont 73 operations de services et 3 utilitaires Gateway. Les routes health MS5/MS6 sont normalisees sous /api/platform/health/ms5 et ms6. Pour chaque action, le role, la propriete, l'etat metier et le contenu doivent tous etre valides. Les reponses ci-dessous sont celles declarees dans le schema, pas une garantie exhaustive.

## MS1 - endpoints

### GET /api/utilisateurs/{id}

Consulter

Acces : JWT ; modification du proprietaire/ADMIN. Lecture par ID authentifiee.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

### PUT /api/utilisateurs/{id}

Modifier

Acces : JWT ; modification du proprietaire/ADMIN. Lecture par ID authentifiee.

Parametres : id (path, requis).

Corps JSON : nom: string *; email: string *; keycloakId: string; nomEntreprise: string; secteur: string; siteWeb: string; ecole: string; githubUrl: string; bio: string. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### DELETE /api/utilisateurs/{id}

Supprimer

Acces : JWT ADMIN.

Parametres : id (path, requis).

Reponses declarees : 204, 401, 403.

### POST /api/utilisateurs/inscription

Creer ou declencher

Acces : Public ; cree le profil MS1, pas le compte Keycloak.

Corps JSON : nom: string *; email: string *; keycloakId: string; role: string *; nomEntreprise: string; secteur: string; siteWeb: string; ecole: string; githubUrl: string; bio: string. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### PATCH /api/entreprises/{id}/validation

Mettre a jour

Acces : JWT ADMIN.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

### GET /api/utilisateurs

Consulter

Acces : JWT ADMIN.

Reponses declarees : 200, 401, 403.

## MS2 - endpoints

### GET /api/hackathons/{id}

Détail d'un hackathon (interne : appelé aussi par MS3, MS4 et MS6)

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Parametres : id (path, requis).

Reponses declarees : 404, 200, 401, 403.

### PUT /api/hackathons/{id}

Modifier un hackathon (propriétaire ou ADMIN)

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Parametres : id (path, requis).

Corps JSON : titre: string *; description: string; organisateurId: string *; dateDebut: string *; dureeHeures: integer *; tailleMaxEquipe: integer *; prix: number. * = requis dans le schema.

Reponses declarees : 403, 404, 401, 400, 200.

### DELETE /api/hackathons/{id}

Supprimer un hackathon (propriétaire ou ADMIN)

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Parametres : id (path, requis).

Reponses declarees : 403, 404, 401, 204.

### GET /api/inscriptions

Inscription d'une équipe (interne : appelé par MS4)

Acces : POST : JWT chef ; GET : compte de service MS4/MS6, pas le participant.

Parametres : equipeId (query, requis), hackathonId (query, optionnel).

Reponses declarees : 404, 200, 401, 403.

### POST /api/inscriptions

Inscrire une équipe à un hackathon (chef d'équipe)

Acces : POST : JWT chef ; GET : compte de service MS4/MS6, pas le participant.

Corps JSON : equipeId: integer *; hackathonId: integer *. * = requis dans le schema.

Reponses declarees : 201, 409, 401, 404, 400, 403.

### GET /api/hackathons

Lister les hackathons

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Reponses declarees : 200, 401, 403.

### POST /api/hackathons

Créer un hackathon (ORGANISATEUR)

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Corps JSON : titre: string *; description: string; organisateurId: string *; dateDebut: string *; dureeHeures: integer *; tailleMaxEquipe: integer *; prix: number. * = requis dans le schema.

Reponses declarees : 201, 503, 403, 401, 400.

### POST /api/equipes

Créer une équipe (le créateur devient chef d'équipe)

Acces : JWT PARTICIPANT/ADMIN pour ecrire ; chef pour inviter, destinataire pour accepter. Lecture equipe : roles metier autorises.

Corps JSON : nom: string *. * = requis dans le schema.

Reponses declarees : 201, 401, 400, 403.

### POST /api/equipes/{id}/invitations

Inviter un membre (chef d'équipe)

Acces : JWT PARTICIPANT/ADMIN pour ecrire ; chef pour inviter, destinataire pour accepter. Lecture equipe : roles metier autorises.

Parametres : id (path, requis).

Corps JSON : utilisateurId: string *. * = requis dans le schema.

Reponses declarees : 409, 201, 404, 403, 401, 503.

### POST /api/equipes/{id}/invitations/{invitationId}/accepter

Accepter une invitation (utilisateur invité)

Acces : JWT PARTICIPANT/ADMIN pour ecrire ; chef pour inviter, destinataire pour accepter. Lecture equipe : roles metier autorises.

Parametres : id (path, requis), invitationId (path, requis).

Reponses declarees : 403, 404, 409, 401, 200.

### PATCH /api/hackathons/{id}/statut

Changer le statut (propriétaire ou ADMIN)

Acces : GET public ; ecritures JWT ORGANISATEUR proprietaire ou ADMIN selon operation.

Parametres : id (path, requis).

Corps JSON : statut: string *. * = requis dans le schema.

Reponses declarees : 200, 403, 409, 400, 404, 401.

### GET /api/equipes/{id}

Détail d'une équipe

Acces : JWT PARTICIPANT/ADMIN pour ecrire ; chef pour inviter, destinataire pour accepter. Lecture equipe : roles metier autorises.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 404, 403.

### GET /api/equipes/{id}/membres

Lister les membres d'une équipe (interne : MS4 et MS6)

Acces : JWT de service MS4 ou MS6 ; les roles humains ne suffisent pas.

Parametres : id (path, requis).

Reponses declarees : 200, 403, 404, 401.

## MS3 - endpoints

### GET /api/problemes/{id}

MS4 / MS6 → MS3 : lire un problème

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

### PUT /api/problemes/{id}

MS3 → MS2 : modifier un problème

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Corps JSON : titre: string *; description: string *; difficulte: string *; points: integer *; limiteTemps: integer *; limiteMemoire: integer *; langagesAcceptes: array; hackathonId: integer *. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### DELETE /api/problemes/{id}

MS3 → MS2 : supprimer un problème

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Reponses declarees : 204, 401, 403.

### GET /api/problemes/cas-tests/{id}

Interne · /api/problemes/cas-tests/{id}

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

### PUT /api/problemes/cas-tests/{id}

Modifier

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Corps JSON : entree: string *; sortieAttendue: string *; visible: boolean; poids: integer. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### DELETE /api/problemes/cas-tests/{id}

Supprimer

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Reponses declarees : 204, 401, 403.

### GET /api/problemes

Base PostgreSQL : lister les problèmes enregistrés

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Reponses declarees : 200, 401, 403.

### POST /api/problemes

MS3 → MS2 : créer un problème

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Corps JSON : titre: string *; description: string *; difficulte: string *; points: integer *; limiteTemps: integer *; limiteMemoire: integer *; langagesAcceptes: array; hackathonId: integer *. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### GET /api/problemes/{problemeId}/cas-tests

Interne · Base PostgreSQL : lister tous les inputs/tests du problème (accès protégé)

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : problemeId (path, requis).

Reponses declarees : 200, 401, 403.

### POST /api/problemes/{problemeId}/cas-tests

Creer ou declencher

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : problemeId (path, requis).

Corps JSON : entree: string *; sortieAttendue: string *; visible: boolean; poids: integer. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### GET /api/problemes/{problemeId}/tests

Interne · Base PostgreSQL : lister tous les inputs/tests du problème (accès protégé)

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : problemeId (path, requis).

Reponses declarees : 200, 401, 403.

### POST /api/problemes/{problemeId}/tests

Creer ou declencher

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : problemeId (path, requis).

Corps JSON : entree: string *; sortieAttendue: string *; visible: boolean; poids: integer. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### GET /api/problemes/{problemeId}/exemples

Base PostgreSQL : afficher les inputs et sorties des tests visibles

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : problemeId (path, requis).

Reponses declarees : 200, 401, 403.

### GET /api/problemes/hackathon/{id}

Base PostgreSQL : lister les problèmes d’un hackathon

Acces : Lectures publiques natives hors tests caches ; ecritures JWT ORGANISATEUR proprietaire/ADMIN. Gateway exige JWT pour ces routes.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

## MS4 - endpoints

### POST /api/soumissions

Creer ou declencher

Acces : POST : JWT participant chef ; lecture : proprietaire/autorise ; meilleures : organisateur proprietaire.

Corps JSON : hackathonId: integer *; problemeId: integer *; equipeId: integer *; langage: string *; code: string *. * = requis dans le schema.

Reponses declarees : 202, 401, 403.

### PATCH /api/soumissions/{id}/statut

Interne · /api/soumissions/{id}/statut

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : id (path, requis), X-MS5-Internal-Token (header, optionnel), X-Internal-Token (header, optionnel).

Corps JSON : statut: string *. * = requis dans le schema.

Reponses declarees : 204, 401, 403.

### GET /api/soumissions/{id}

Consulter

Acces : POST : JWT participant chef ; lecture : proprietaire/autorise ; meilleures : organisateur proprietaire.

Parametres : id (path, requis), X-MS5-Internal-Token (header, optionnel), X-Internal-Token (header, optionnel).

Reponses declarees : 200, 401, 403.

### GET /api/soumissions/meilleures

Consulter

Acces : POST : JWT participant chef ; lecture : proprietaire/autorise ; meilleures : organisateur proprietaire.

Parametres : problemeId (query, requis).

Reponses declarees : 200, 401, 403.

## MS5 - endpoints

### GET /api/platform/health/ms5

État du service et de la base

Acces : Utilitaire : health/schema publics selon route ; autres lectures Gateway avec JWT.

Reponses declarees : 200, 401, 403.

### GET /api/executions/test

Test manuel du service et des runners Python/Java

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; diagnostic et lecture source reserves aux operateurs.

Reponses declarees : 200, 401, 403.

### GET /api/executions/communications/hackathons/{hackathon_id}

MS5 → MS2 : consulter le hackathon

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; diagnostic et lecture source reserves aux operateurs.

Parametres : hackathon_id (path, requis).

Reponses declarees : 200, 422, 401, 403.

### GET /api/executions/communications/hackathons/{hackathon_id}/classement

MS5 → MS2 + MS6 : contexte et classement

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; diagnostic et lecture source reserves aux operateurs.

Parametres : hackathon_id (path, requis).

Reponses declarees : 200, 422, 401, 403.

### GET /api/executions/communications/notifications

Vérifier les notifications de statut MS4 et les événements RabbitMQ

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; diagnostic et lecture source reserves aux operateurs.

Parametres : soumissionId (query, optionnel), limit (query, optionnel).

Reponses declarees : 200, 422, 401, 403.

### POST /api/executions

Interne · Feign : exécuter une soumission existante (MS4 → MS3 → MS6)

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Corps JSON : soumissionId: string *. * = requis dans le schema.

Reponses declarees : 202, 400, 404, 409, 503, 422, 401, 403.

### GET /api/executions

Base MySQL : lister les exécutions enregistrées

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Parametres : soumissionId (query, optionnel), hackathonId (query, optionnel), problemeId (query, optionnel), equipeId (query, optionnel), statut (query, optionnel), limit (query, optionnel), offset (query, optionnel).

Reponses declarees : 200, 422, 401, 403.

### POST /api/executions/requests

RabbitMQ → MS5 → MS4, MS3, MS6 : publier une soumission

Acces : JWT MS4, ADMIN ou EXECUTION_OPERATOR.

Corps JSON : soumissionId: string *. * = requis dans le schema.

Reponses declarees : 202, 422, 401, 403.

### POST /api/executions/evaluate

Évaluer du code avec des tests fournis directement (sans MS3/MS4/MS6)

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Corps JSON : code: string *; langage: string *; tests: array *. * = requis dans le schema.

Reponses declarees : 200, 422, 401, 403.

### POST /api/executions/evaluate/{probleme_id}

Évaluer du code avec les cas de test de MS3

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Parametres : probleme_id (path, requis).

Corps JSON : code: string *; langage: string *. * = requis dans le schema.

Reponses declarees : 200, 404, 409, 503, 422, 401, 403.

### POST /api/executions/evaluate/{probleme_id}/score

MS3 → MS5 → MS6 : évaluer et transmettre le score

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Parametres : probleme_id (path, requis).

Corps JSON : code: string *; langage: string *; hackathonId: integer *; equipeId: integer *; soumissionId: string. * = requis dans le schema.

Reponses declarees : 200, 404, 409, 503, 422, 401, 403.

### GET /api/executions/meilleures

Interne · Meilleure exécution terminée par équipe pour un problème

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : problemeId (query, requis).

Reponses declarees : 200, 422, 401, 403.

### GET /api/executions/{soumission_id}

Base MySQL : lire l’exécution par soumissionId

Acces : JWT ; lecture execution par proprietaire ou ADMIN/EXECUTION_OPERATOR. Source soumission controlee aussi par MS4.

Parametres : soumission_id (path, requis).

Reponses declarees : 200, 404, 422, 401, 403.

### PATCH /api/executions/{soumission_id}

Modifier la note d’une exécution

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Parametres : soumission_id (path, requis).

Corps JSON : note: objet *. * = requis dans le schema.

Reponses declarees : 200, 422, 401, 403.

### DELETE /api/executions/{soumission_id}

Archiver une exécution terminée ou en erreur

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; respecter la propriete et le contrat natif.

Parametres : soumission_id (path, requis).

Reponses declarees : 204, 422, 401, 403.

### GET /api/executions/{soumission_id}/soumission

MS5 → MS4 : afficher la soumission source liée à une exécution

Acces : JWT ADMIN ou EXECUTION_OPERATOR ; diagnostic et lecture source reserves aux operateurs.

Parametres : soumission_id (path, requis).

Reponses declarees : 200, 422, 401, 403.

## MS6 - endpoints

### POST /api/classements/scores

Interne · MS5 → MS6 → MS3 : recevoir un score

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Parametres : x-internal-token (header, requis), authorization (header, requis).

Corps JSON : hackathonId: string *; equipeId: string *; problemeId: string *; soumissionId: string *; pourcentage: number *. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### GET /api/classements/scores

Base PostgreSQL : lister les meilleurs scores enregistrés

Acces : GET JWT ADMIN/ORGANISATEUR/MS5/EXECUTION_OPERATOR ; POST interne (voir matrice).

Parametres : authorization (header, requis), hackathonId (query, optionnel), equipeId (query, optionnel), problemeId (query, optionnel), soumissionId (query, optionnel), limit (query, optionnel), offset (query, optionnel).

Reponses declarees : 200, 401, 403.

### GET /api/classements

Base PostgreSQL : lister les hackathons ayant un classement

Acces : Lecture native publique ; Gateway exige JWT.

Reponses declarees : 200, 401, 403.

### GET /api/classements/{hackathonId}

Consulter les points et le rang des équipes

Acces : Lecture native publique ; Gateway exige JWT.

Parametres : hackathonId (path, requis).

Reponses declarees : 200, 401, 403.

### GET /api/classements/{hackathonId}/resolveurs

MS7 → MS6 : consulter les équipes ayant résolu un problème

Acces : Lecture native publique ; Gateway exige JWT.

Parametres : hackathonId (path, requis), problemeId (query, requis).

Reponses declarees : 200, 401, 403.

### POST /api/classements/{hackathonId}/validation

MS6 → MS2 puis MS7 : valider le classement final

Acces : JWT ADMIN ou ORGANISATEUR proprietaire ; MS6 verifie MS2.

Parametres : hackathonId (path, requis), authorization (header, requis).

Reponses declarees : 201, 401, 403.

### DELETE /api/classements/{hackathonId}/equipes/{equipeId}/problemes/{problemeId}

MS6 → MS2 : supprimer un score avant validation

Acces : JWT ADMIN ou ORGANISATEUR proprietaire ; MS6 verifie MS2.

Parametres : hackathonId (path, requis), equipeId (path, requis), problemeId (path, requis), authorization (header, requis).

Reponses declarees : 200, 401, 403.

### GET /api/platform/health/ms6

Consulter

Acces : Utilitaire : health/schema publics selon route ; autres lectures Gateway avec JWT.

Reponses declarees : 200, 401, 403.

## MS7 - endpoints

### GET /api/recrutements

Consulter

Acces : JWT ORGANISATEUR/ADMIN ; entreprise propre pour recruter/lister ; acces candidat autorise a sa candidature.

Parametres : entrepriseId (query, requis).

Reponses declarees : 200, 401, 403.

### POST /api/recrutements

MS7 → MS1 → SMTP : présélectionner et programmer le contact

Acces : JWT ORGANISATEUR/ADMIN ; entreprise propre pour recruter/lister ; acces candidat autorise a sa candidature.

Corps JSON : entrepriseId: string *; userId: string *; hackathonId: integer *. * = requis dans le schema.

Reponses declarees : 201, 401, 403.

### GET /api/portfolios/{userId}

Lire un portfolio : propriétaire, ADMIN ou recruteur si visible

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (path, requis).

Reponses declarees : 200, 401, 403.

### POST /api/portfolios/{userId}

Créer le portfolio du propriétaire, privé par défaut

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (path, requis).

Reponses declarees : 200, 401, 403.

### DELETE /api/portfolios/{userId}

Supprimer

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (path, requis).

Reponses declarees : 204, 401, 403.

### PATCH /api/portfolios/{userId}

Modifier badges et compétences du propriétaire

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (path, requis).

Corps JSON : badges: array *; competences: array *. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### POST /api/portfolios/participations

Interne · MS6 → MS7 : enregistrer une participation validée (rôle MS6 ou ADMIN)

Acces : Interne : 403 via Gateway ; appel direct avec permission/secret cible (matrice section 5).

Corps JSON : userId: string *; hackathonId: integer *; titreHackathon: string *; rang: integer; score: number; problemesResolus: integer; equipeId: integer. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### PATCH /api/portfolios/{userId}/visibilite

Choisir la visibilité aux recruteurs

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (path, requis).

Corps JSON : visible: boolean *. * = requis dans le schema.

Reponses declarees : 200, 401, 403.

### GET /api/recrutements/{id}

Consulter

Acces : JWT ORGANISATEUR/ADMIN ; entreprise propre pour recruter/lister ; acces candidat autorise a sa candidature.

Parametres : id (path, requis).

Reponses declarees : 200, 401, 403.

### GET /api/recrutements/historique

Base MongoDB : lister les candidatures et leur état de contact

Acces : JWT ORGANISATEUR/ADMIN ; entreprise propre pour recruter/lister ; acces candidat autorise a sa candidature.

Parametres : userId (query, optionnel), entrepriseId (query, optionnel), hackathonId (query, optionnel), statut (query, optionnel), limit (query, optionnel), offset (query, optionnel).

Reponses declarees : 200, 401, 403.

### GET /api/recrutements/candidats

MS7 → MS6 : filtrer les candidats visibles

Acces : JWT ORGANISATEUR/ADMIN ; entreprise propre pour recruter/lister ; acces candidat autorise a sa candidature.

Parametres : hackathonId (query, requis), top (query, optionnel), problemeResolu (query, optionnel), problemeId (query, optionnel).

Reponses declarees : 200, 401, 403.

### GET /api/portfolios

Base MongoDB : lister les portfolios enregistrés

Acces : JWT : proprietaire/ADMIN ; recruteur autorise si portfolio visible. Ne pas supposer un acces visiteur anonyme.

Parametres : userId (query, optionnel), hackathonId (query, optionnel), limit (query, optionnel), offset (query, optionnel).

Reponses declarees : 200, 401, 403.

## Gateway - utilitaires - endpoints

### GET /api/platform/scenarios

GET : parcours, JSON et vérifications par MS

Acces : Utilitaire : health/schema publics selon route ; autres lectures Gateway avec JWT.

Reponses declarees : 200, 401, 503.

### GET /api/platform/services

Eureka : services enregistrés et instances UP

Acces : Utilitaire : health/schema publics selon route ; autres lectures Gateway avec JWT.

Reponses declarees : 200, 401, 503.

### GET /api/platform/health/{service}

Vérifier la réponse HTTP d’un microservice

Acces : Utilitaire : health/schema publics selon route ; autres lectures Gateway avec JWT.

Parametres : service (path, requis).

Reponses declarees : 200, 401, 503.
