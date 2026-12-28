# Démonstration devant le professeur : Feign, RabbitMQ et sécurité

## Ouvrir les preuves

- Swagger : http://localhost:8080/swagger-ui.html → **Validation - Communications** (sélection par défaut).
- RabbitMQ : http://localhost:15672/#/queues (utilisateur challengehub, mot de passe local RABBITMQ_PASSWORD, ne pas afficher le .env complet).
- Mailpit : http://localhost:8025.
- Eureka : http://localhost:8761 (découverte, pas preuve de l’appel métier).

Terminal à laisser ouvert avant les actions :

```sh
docker compose -f infrastructure/docker-compose.yml logs -f --since 1m execution-feign probleme-service talent-service
```

`---> GET/POST/PATCH ...` montre l’envoi ; `<--- HTTP/... 200/201/204 (xx ms)` montre la réception de la réponse. Les traces BASIC ne montrent pas de secrets ni de tests cachés. Feign utilise HTTP synchrone, pas une queue de messages. MS6 utilise son propre client HTTP, pas OpenFeign.

## 1. Se connecter

Un seul formulaire dans la vue Validation : Keycloak, client `challengehub-swagger`, secret vide, cocher openid.

- execution-demo : tests Feign MS5 et résultats/notifications.
- candidat-demo : soumission MS4 et visibilité de son portfolio.
- organisateur-demo : problèmes, clôture, validation et recrutement.

Changer de compte par Logout puis Authorize. Les mots de passe sont ceux configurés localement, jamais inclus dans les schémas Swagger. Une expiration donne 401 : se reconnecter.

## 2. Montrer Feign sans écriture

Compte execution-demo, section 02 : POST `/api/executions/evaluate/9`. Le JSON d’addition est prérempli. Attendu ACCEPTED et 100 %. Dans le terminal : `ProblemesClient#tests` → MS3 → 200. Cette route ne persiste pas de soumission.

GET `/api/executions/communications/hackathons/12` montre MS5 → MS2. Le contexte/classement du scénario historique 11 montre MS5 → MS2 + MS6.

## 3. Voir réellement un message en queue

Le nouveau scénario préparé est **hackathon 12, problème 9, équipe 6**, EN_COURS lors de sa préparation, sans soumission. Charger d’abord Swagger pendant que tous les services tournent. Ne pas recharger le catalogue pendant la pause : il récupère les documentations des services via Eureka.

Arrêter uniquement le consommateur MS5 :

```sh
docker compose -f infrastructure/docker-compose.yml stop execution-service
```

Compte candidat-demo, section 03, POST `/api/soumissions` avec l’exemple prérempli :

```json
{
  "hackathonId": 12,
  "problemeId": 9,
  "equipeId": 6,
  "langage": "PYTHON",
  "code": "a,b=map(int,input().split())\nprint(a+b)"
}
```

Copier l’ID réel retourné. MS4 vérifie MS2/MS3, enregistre le document et publie automatiquement dans RabbitMQ. Ne pas lancer en plus POST `/api/executions/requests` pour cette même action.

Dans RabbitMQ, ouvrir `execution.requests` : **Ready ≥ 1**, **Consumers = 0**. Ouvrir **Get messages** avec réinsertion/requeue activée. Montrer le JSON `soumissionId` avec le même ID que Swagger. Ne pas purger la queue. Les compteurs peuvent prendre quelques secondes à se rafraîchir.

Redémarrer MS5, même en cas d’interruption :

```sh
docker compose -f infrastructure/docker-compose.yml start execution-service
```

Observer le consumer qui réapparaît et les messages consommés. Dans le terminal : lecture MS4, tests MS3 et envoi du score MS6 via execution-feign. La queue peut redevenir vide immédiatement ; ce n’est pas un échec. La reprise Eureka peut demander quelques secondes avant que la Gateway retrouve MS5.

`POST /api/executions/requests` reste disponible comme test manuel complémentaire. Son exemple historique est déjà traité : il montre une publication, mais l’idempotence empêche une nouvelle exécution. Ne pas attendre de nouveaux appels d’exécution avec cet ancien ID.

## 4. Relier message et résultat

Compte execution-demo, section 04 : remplacer l’ID historique prérempli par celui retourné par la nouvelle création.

- GET `/api/executions/{soumission_id}` : TERMINEE, ACCEPTED, 100 %, scoreTransmis=true.
- GET `/api/executions/communications/notifications?soumissionId=...` : statut MS4 et publication RabbitMQ confirmés ; les reprises peuvent prendre une minute.
- Dans RabbitMQ `execution.notifications` : Get messages avec requeue, chercher le même soumissionId et `execution.completed`.
- Avec candidat-demo, GET `/api/soumissions/{id}` : EXÉCUTÉE.
- Avec organisateur-demo, scores et classement du hackathon 12 : 150 points pour l’équipe 6.

`envoyee=true` prouve l’envoi confirmé ; cela ne prouve pas qu’un consommateur externe de notification a lu l’événement. Les données finales démontrent le traitement de la demande d’exécution.

## 5. Démontrer Talent et l’email

Après réception du score, section 05, organisateur-demo : clôturer 12 avec le JSON CLOTURE, puis POST validation de son classement (sans corps). Ces opérations sont finales : il ne faudra plus créer de soumission sur 12 après clôture.

MS6 appelle MS2 avec son compte de service, puis livre une participation à MS7. Lire le portfolio et vérifier hackathon 12. Avec candidat-demo, rendre le portfolio visible si nécessaire. Revenir à organisateur-demo : filtrer top/résolveurs, observer `ClassementClient` dans les logs, puis POST recrutement avec le JSON prérempli.

Conserver l’ID de candidature retourné. Observer `UtilisateurClient` → MS1 → HTTP 200. Dans Mailpit, montrer le nouvel email pour hackathon 12. Relire la candidature avec le nouvel ID : CONTACTE et dateContact. Le mail vient de SMTP ; il est distinct des événements RabbitMQ.

## 6. Démontrer la sécurité

- Logout, puis appeler GET `/api/executions` depuis Application complète : **401** attendu.
- Avec candidat-demo, POST évaluation MS5 : **403** attendu (mauvais rôle).
- Avec un compte connecté, section 06 : POST score interne via Gateway → **403**, même si le JSON est valide.
- Les tests cachés ne sont pas exposés par la Gateway. Le rôle propriétaire et les comptes de service restent contrôlés dans les services.

Revenir au bon compte après le test. Ne pas désactiver la sécurité pour obtenir un 200.

## Preuve déjà vérifiée

La même procédure pause/publication/requeue/reprise a été exécutée sur **hackathon 11, problème 8, équipe 5**. Un message Ready=1 et Consumers=0 a été observé, puis consommation, ACCEPTED 100 %, score, portfolio et email reçus. Les identifiants sont dans `verification-validation-prof.json`. Les lectures préremplies du Swagger pointent sur ce scénario terminé ; les écritures préparées pointent sur 12. Ces prérequis sont des données locales, pas des ressources créées automatiquement par Swagger.
