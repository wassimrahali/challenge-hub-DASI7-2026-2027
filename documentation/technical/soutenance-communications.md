# Montrer les communications à l’enseignant

Ouvrir le [mode soutenance](http://localhost:3000/#teacher), le [Swagger global](http://localhost:8080/swagger-ui.html), [RabbitMQ](http://localhost:15672), [Eureka](http://localhost:8761) et [Mailpit](http://localhost:8025).

Eureka prouve la découverte des services. Une trace OpenFeign avec réponse HTTP, un message RabbitMQ et une lecture du résultat enregistré prouvent les échanges effectifs.

## 1. OpenFeign : regarder les appels réels

Depuis la racine du projet, laisser ce terminal ouvert avant de lancer une action :

```sh
docker compose -f infrastructure/docker-compose.yml logs -f --since 2m execution-feign probleme-service talent-service
```

Les traces BASIC affichent `---> GET/POST ...` puis `<--- HTTP/... 200/201 ...` et la durée. Elles ne journalisent ni jetons, ni corps, ni tests cachés. Le composant `execution-feign` est le client Java OpenFeign utilisé par MS5 Python.

Pour une démonstration sans écriture : dans Swagger, avec execution-demo, POST `/api/executions/evaluate/6`, langage PYTHON et code d’addition. Observer l’appel HTTP aux tests de MS3. Avec organisateur-demo, le filtrage des candidats de MS7 pour le hackathon 8 appelle MS6.

## 2. RabbitMQ : montrer publication, consommation et notification

Se connecter au broker avec l’utilisateur `challengehub` et le mot de passe configuré dans `RABBITMQ_PASSWORD` du fichier local `infrastructure/.env`. Ne pas afficher le fichier complet devant l’enseignant.

Dans **Queues and Streams** :

- `execution.requests` : observer le consumer et les compteurs publish/deliver/ack pendant la soumission. Une file vide après traitement est normale.
- `execution.notifications` : ouvrir **Get messages** avec réinsertion/requeue activée. Montrer un événement `execution.completed` et son identifiant de soumission. Ne pas utiliser Purge.
- `classements.events` : observer les événements de score et de validation.

Un message publié prouve l’envoi. Le compteur de consommation et le résultat persistant prouvent son traitement. RabbitMQ déclenche MS5 ; les appels suivants vers MS4, MS3 et MS6 utilisent HTTP/OpenFeign. L’email de recrutement est envoyé séparément par SMTP.

## 3. Démonstration complète préparée

Les prérequis ont été créés : hackathon **9**, problème **6**, équipe **3**, membre réel et inscription. Aucune soumission n’a été créée lors de cette préparation. Vérifier l’état actuel avant de réutiliser le scénario : il ne doit pas être clôturé.

Dans Swagger global : Authorize, connexion **candidat-demo**, POST `/api/soumissions` :

```json
{
  "hackathonId": 9,
  "problemeId": 6,
  "equipeId": 3,
  "langage": "PYTHON",
  "code": "a,b=map(int,input().split())\nprint(a+b)"
}
```

Conserver l’ID réel retourné. Cette route normale de MS4 déclenche le traitement automatiquement : ne pas lancer en plus une seconde demande RabbitMQ pour la même soumission.

Observer simultanément le terminal Feign et RabbitMQ. Puis avec execution-demo, consulter GET `/api/executions` et rechercher cet ID, GET `/api/executions/{soumissionId}` et GET `/api/executions/communications/notifications`. Attendre le résultat final : ACCEPTED, 100 %, score transmis ; les notifications peuvent être livrées après la réponse initiale.

Relire la soumission dans MS4 avec son ID et vérifier son statut final. Dans MS6, GET `/api/classements/scores?hackathonId=9` et GET `/api/classements/9` montrent les points enregistrés. Ces lectures interrogent les bases des services ; le frontend affiche aussi des données réelles, mais son bouton de vérification ne crée pas de nouvelles notifications.

## 4. Classement → Talent → email visible

Changer de compte Swagger : Logout puis Authorize avec **organisateur-demo**. Fermer le hackathon par PATCH `/api/hackathons/9/statut` avec le statut `CLOTURE` selon le schéma Swagger, puis POST `/api/classements/9/validation`.

Observer la validation MS6 → MS2 puis la transmission MS6 → MS7. Relire GET `/api/portfolios/06d7c88b-c339-4163-a479-a1489769307b` : la participation au hackathon 9 doit apparaître. Le filtre GET `/api/recrutements/candidats?hackathonId=9&top=1&problemeId=6` permet aussi de montrer les appels Feign MS7 → MS6.

POST `/api/recrutements` avec :

```json
{
  "entrepriseId": "025c1186-f227-4052-898f-473ac6c11738",
  "userId": "06d7c88b-c339-4163-a479-a1489769307b",
  "hackathonId": 9
}
```

Observer MS7 → MS1 dans les logs, puis ouvrir Mailpit : l’email reçu par le SMTP local constitue la preuve de notification. Relire la candidature retournée : après traitement, `CONTACTE` et `dateContact` confirment l’envoi ; `PRESELECTIONNE` signifie que l’envoi reste à effectuer ou à reprendre.

## 5. Montrer les bases

Utiliser les GET de liste et de détail avant/après l’action : MS3 problèmes et exemples, MS5 exécutions et notifications, MS6 scores et classement, MS7 portfolios et candidatures. Pour MS3, les exemples publics ne révèlent pas les tests cachés ; les listes internes sont protégées.

Pour une preuve directe dans un outil de base de données, effectuer uniquement une lecture et filtrer par les IDs ci-dessus : PostgreSQL pour problèmes/classement, MySQL pour exécutions, MongoDB pour portfolios/candidatures. Comparer les mêmes identifiants avec ceux du message RabbitMQ et de la réponse Swagger.

Le scénario historique du hackathon 8 est déjà terminé et permet une consultation immédiate. Le scénario 9 sert à montrer une nouvelle action en direct. Aucun changement au code de MS4 n’a été nécessaire pour cette démonstration.
