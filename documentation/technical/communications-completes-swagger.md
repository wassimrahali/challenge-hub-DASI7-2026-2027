> **Guide historique.** Pour la démonstration avec les contrats actuels MS2/MS4 et le Swagger professionnel, utiliser [soutenance-communications.md](soutenance-communications.md) et la définition **Validation - Communications**. Les anciens identifiants et certaines étapes de ce document ne s’appliquent plus à une nouvelle création.

# Communications complètes — Problèmes, Classement et Talent

Les communications du scénario ci-dessous ont été testées avec les services réels
sous Docker, les bases PostgreSQL/MySQL/MongoDB, Eureka, Keycloak et SMTP local.
Aucun code MS4 ou MS5 n’a été modifié pour ce complément.

```mermaid
flowchart LR
  MS3[MS3 Problèmes] -->|Feign : hackathon et propriétaire| MS2[MS2 Hackathons et équipes]
  MS5[MS5 Exécution existant] -->|Tests protégés| MS3
  MS5 -->|Pourcentage| MS6[MS6 Classement]
  MS6 -->|Points du problème| MS3
  MS6 -->|Clôture, équipe, inscription, membres| MS2
  MS6 -->|REST + JWT MS6 : participation validée| MS7[MS7 Talent]
  MS7 -->|Feign : classement et résolveurs| MS6
  MS7 -->|Feign : adresse du candidat| MS1[MS1 Utilisateurs]
  MS2 -->|Eureka : vérifier un participant| MS1
  MS7 -->|Présélection| SMTP[Mailpit / SMTP]
  MS3 -->|Outbox et confirmations| Rabbit[RabbitMQ]
  MS6 -->|Outbox et confirmations| Rabbit
```

MS3 et MS7 utilisent OpenFeign. MS6, écrit en NestJS, utilise son client REST avec
résolution Eureka, timeouts et tentatives de reprise. Chaque service conserve sa
propre base ; aucun service ne lit directement la base d’un autre.

## Comptes et Swagger

| Swagger | Client OAuth | Compte utile |
| --- | --- | --- |
| http://localhost:8082/swagger-ui.html | `execution-swagger` | `organisateur-demo` |
| http://localhost:8083/swagger-ui.html | `execution-swagger` | `organisateur-demo` |
| http://localhost:8086/docs | `execution-swagger` | `organisateur-demo` |
| http://localhost:8087/swagger-ui.html | `talent-swagger` | `organisateur-demo` ou `candidat-demo` |

Dans Authorize, choisir la connexion OAuth, laisser le secret vide, cocher openid.
Les mots de passe locaux sont uniquement dans `infrastructure/.env` :
`DEMO_ORGANISATEUR_PASSWORD` et `DEMO_CANDIDAT_PASSWORD`. Aucun de ces comptes
n’a le rôle ADMIN. `execution-demo` et son rôle EXECUTION_OPERATOR restent utiles
pour lancer une évaluation MS5, pas pour modifier les problèmes ou valider un classement.

Les JWT ont une durée de cinq minutes. Refaire Authorize après expiration. Les
claims `userId` numérique (MS2/MS3/MS6) et `ms1_user_id` UUID (MS1/MS7) proviennent
d’attributs Keycloak déclarés avec édition réservée à l’administrateur. Les
utilisateurs ne peuvent pas changer eux-mêmes leur identité métier.

## Données réelles déjà créées et conservées

Le fichier [demo-communications.json](demo-communications.json) contient les
identifiants du scénario terminé. Ils permettent de constater les données en base,
sans recréer ni relancer le scénario.

| Donnée | Identifiant / résultat |
| --- | --- |
| Hackathon | `7`, statut `CLOTURE` |
| Problème | `4`, somme de deux entiers, 150 points |
| Équipe | `1`, inscrite au hackathon 7 |
| Participant MS1 | `06d7c88b-c339-4163-a479-a1489769307b` |
| Entreprise/organisateur MS1 | `025c1186-f227-4052-898f-473ac6c11738` |
| Exécution MS5 | `swagger-302b6b8e25ae4ca1881cab1a62237688`, ACCEPTED 100 % |
| Classement | 150 points, rang 1, validé |
| Candidature | `6b273f3714f2ea6f1bfdbce9`, CONTACTE et date renseignée |

Ce soumissionId vient de la route d’évaluation MS5 avec score : il n’a pas de
document source MS4. Cela n’affecte pas les tests des communications MS3/MS6/MS7.

## Consulter les preuves dans Swagger

Avec `organisateur-demo` :

1. **MS2** : `GET /api/hackathons/7`, `GET /api/equipes/1`,
   `GET /api/equipes/1/membres`, `GET /api/inscriptions?equipeId=1`.
2. **MS3** : `GET /api/problemes/4`, `GET /api/problemes/4/exemples` (un visible),
   `GET /api/problemes/4/tests` (deux cas, accès propriétaire).
   Un PARTICIPANT reçoit 403 pour les cas cachés.
3. **MS6** : `GET /api/classements/scores?hackathonId=7`,
   `GET /api/classements/7` : meilleur score de 150 points, rang 1, `valide=true`.
4. **Talent** : `GET /api/portfolios?hackathonId=7` et
   `GET /api/recrutements/candidats?hackathonId=7&top=1&problemeId=4`.
   Le second appel déclenche les clients Feign MS7 → MS6.
5. **Talent** : `GET /api/recrutements/historique?hackathonId=7`, ou
   `GET /api/recrutements/6b273f3714f2ea6f1bfdbce9` : CONTACTE.
6. **Mailpit** : http://localhost:8025 contient l’email local envoyé à
   `candidat-demo@example.test` pour le hackathon 7. Aucun email externe envoyé.
7. **RabbitMQ** : `problemes.events` et `classements.events` contiennent les
   événements persistants. Les outboxes du scénario ont été livrées.

Avec `candidat-demo`, lire son portfolio par UUID et ses candidatures. Les autres
portfolios privés et candidatures restent inaccessibles.

## Rejouer le parcours avec un nouveau hackathon

Le hackathon 7 est clôturé et son classement est figé. Pour tester les écritures,
créer un nouveau hackathon et reprendre les identifiants retournés à chaque étape.

1. MS2 `POST /api/hackathons`, compte organisateur :

```json
{"titre":"Nouvelle démonstration","description":"Parcours de test","organisateurId":1,"dateDebut":"2026-12-21T09:00:00","dureeHeures":24,"tailleMaxEquipe":4,"prix":1000}
```

2. MS3 `POST /api/problemes` avec **le nouvel hackathonId** :

```json
{"titre":"Somme","description":"Afficher la somme de deux entiers","difficulte":"FACILE","points":150,"limiteTempsMs":2000,"limiteMemoireMo":256,"langagesAcceptes":["PYTHON","JAVA"],"hackathonId":7}
```

Le `7` est un exemple : remplacer par l’identifiant obtenu à l’étape 1.
Ajouter deux tests avec `POST /api/problemes/{nouveauProblemeId}/tests` :

```json
{"entree":"2 3","sortieAttendue":"5","visible":true,"poids":1}
```

```json
{"entree":"17 25","sortieAttendue":"42","visible":false,"poids":3}
```

3. MS2 `POST /api/equipes` avec le nouvel hackathonId :

```json
{"hackathonId":7,"nom":"Équipe démonstration"}
```

Puis `POST /api/equipes/{nouvelleEquipeId}/membres` :

```json
{"utilisateurId":"06d7c88b-c339-4163-a479-a1489769307b","userId":2}
```

`utilisateurId` est l’UUID MS1 réel ; `userId` est uniquement la compatibilité
numérique existante. L’ajout vérifie MS1 via Eureka.

4. MS2 `PATCH /api/hackathons/{nouveauHackathonId}/statut` :

```json
{"statut":"INSCRIPTIONS_OUVERTES"}
```

Inscrire l’équipe avec `POST /api/inscriptions` (adapter les deux IDs) :

```json
{"hackathonId":7,"equipeId":1}
```

Puis passer le statut à `EN_COURS`. Les membres sont alors figés.

5. Dans MS5 avec `execution-demo`, évaluer le nouveau problème via
   `POST /api/executions/evaluate/{nouveauProblemeId}/score`. Adapter les IDs :

```json
{"hackathonId":7,"equipeId":1,"langage":"PYTHON","code":"a,b=map(int,input().split())\nprint(a+b)"}
```

6. MS2 : passer le hackathon à `CLOTURE`. MS6 : appeler
   `POST /api/classements/{nouveauHackathonId}/validation`, sans corps, compte
   organisateur. HTTP 201, classement validé. MS6 programme les participations
   vers MS7 et reprend les envois échoués. Répéter la validation ne crée pas de
   participation en double.
7. Dans Talent avec le candidat, rendre son portfolio visible si nécessaire :
   `PATCH /api/portfolios/{userId}/visibilite`, corps `{"visible":true}`.
8. Dans Talent avec l’organisateur, présélectionner pour le **nouveau** hackathon :

```json
{"entrepriseId":"025c1186-f227-4052-898f-473ac6c11738","userId":"06d7c88b-c339-4163-a479-a1489769307b","hackathonId":7}
```

Le scheduler lit MS1, envoie dans Mailpit et passe la candidature à CONTACTE.
Une deuxième présélection du même candidat/hackathon renvoie 409.

## Résilience et limites

Les publications RabbitMQ, participations Talent et emails utilisent des reprises
persistées. La livraison est au moins une fois : les destinataires doivent
respecter l’idempotence (eventId, équipe/problème, participant/hackathon). Une panne
après acceptation SMTP et avant le commit peut produire un email en double.
Le SMTP par défaut est une capture locale ; pour une livraison réelle, configurer
les paramètres SMTP. Les scénarios testés n’exigent aucun changement MS4.
