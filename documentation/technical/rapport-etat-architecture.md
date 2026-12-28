# Rapport synthétique — état de ChallengeHub

Périmètre : backend, infrastructure locale et scénario interservices après reconstruction. Référence Git : `65aefef`, avec les corrections locales MS3/MS7 et de configuration. Les corrections ne sont pas encore publiées. Ce rapport ne constitue ni un audit de production ni une mesure de couverture des tests.

## 1. Conclusion

Le parcours principal fonctionne avec les nouvelles versions : création du hackathon, problème et tests, soumission, consommation RabbitMQ, exécution isolée, enregistrement du résultat, calcul du score, validation du classement, portfolio puis recrutement avec email SMTP local.

Preuve conservée dans [verification-communications-apres-pull.json](verification-communications-apres-pull.json) : hackathon **10**, problème **7**, équipe **4**, soumission `6b2ca63c2d56dc669828fb6d`, verdict **ACCEPTED**, **100 %**, candidature **CONTACTE** et email identifié dans Mailpit. Les 100 % concernent les cas de test de cette soumission, pas l’achèvement du projet.

Les contrôles suivants passent : **MS3 : 5 tests**, **MS5 : 29 tests**, **MS7 : 9 tests**. Le test d’intégration PostgreSQL de MS6 a également réussi avec le code du dernier pull : meilleur score concurrent, total, rang, résolution, validation et gel. Ce test utilise des clients distants simulés ; le scénario réel valide séparément les communications entre services.

## 2. Les warnings de la capture

La capture contient **14 avertissements et 1 information**, sans erreur rouge :

| Avertissement | Explication | Action utile |
|---|---|---|
| Imports inutilisés : Map, MessageDeliveryMode, MessageProperties, Positive | Nettoyage de code, sans effet sur les échanges validés | Supprimer uniquement les imports réellement inutilisés lors d’un nettoyage autorisé |
| 7 méthodes fallback de MS4 « never used locally » | Elles sont référencées par leur nom dans `@CircuitBreaker(fallbackMethod=...)`. L’analyse statique ne voit pas nécessairement l’appel par réflexion | Ne pas les supprimer ; vérifier leur activation avec des tests de panne |
| Champs mailPending/mailNextAttempt/mailLockedUntil « not used » | Spring Data MongoDB les persiste par réflexion ; le scheduler les lit/modifie via Criteria et Update | Les conserver ; documenter cet usage ou utiliser une suppression ciblée du warning si nécessaire |
| pom.xml « may need reload » | L’éditeur n’a pas rechargé son modèle Maven après modification | Recharger le projet Maven/Java dans VS Code |

Le nombre de warnings ne permet pas de déduire un pourcentage d’avancement. Les masquer globalement ne prouverait pas que le projet est correct. Aucun changement de code MS2/MS4 n’a été effectué pour les faire disparaître.

D’autres avertissements d’exécution sont à distinguer : certains logs Spring signalent une tentative de connexion optionnelle au Config Server sur `localhost:8888` depuis un conteneur. Le service peut démarrer grâce à sa configuration locale/environnement ; il reste à harmoniser ces imports pour que l’utilisation effective de la configuration centralisée soit claire. Les messages de cache LoadBalancer/Caffeine ou de dépréciation des outils de test ne sont pas des échecs du scénario principal.

## 3. Infrastructure

| Composant | Rôle | État observé et limites |
|---|---|---|
| Eureka, port 8761 | Registre des instances et découverte par noms logiques | Les 7 API sont découvertes. Les clients utilisent un registre/cache pour choisir l’instance ; les requêtes métier ne traversent pas Eureka. UP prouve l’enregistrement, pas chaque communication |
| Docker Compose | Construction, réseau commun, services et volumes des bases | **18 conteneurs en cours d’exécution** lors du relevé ; services reconstruits et scénario validé. Les volumes conservent les données ; les secrets sont exclus de Git |
| API Gateway, port 8080 | Point d’entrée HTTP, routage vers Eureka, contrôle JWT, protection de routes internes et Swagger | Catalogue global vérifié : **7 MS, 76 opérations, 161 références résolues**. Certaines routes restent réservées aux appels directs entre services |
| Config Server, port 8888 | Configuration centralisée | Présent ; l’utilisation effective doit encore être harmonisée côté imports Spring. Le fonctionnement actuel ne démontre pas que chaque valeur provient de ce serveur |
| Keycloak, port 8180 | Authentification, rôles, JWT, comptes de service et audiences | Connexion utilisateur et appels authentifiés testés. MS3 vérifie le propriétaire par sub ; MS7 utilise un client dédié pour MS1 |
| RabbitMQ, port 15672 pour l’interface | Courtier de messages asynchrones | Consumer actif sur execution.requests ; notification execution.completed émise et enregistrée. execution.failed vide lors du relevé |
| Mailpit, port 8025 | Réception SMTP locale de démonstration | Email du recrutement réellement reçu. Cela ne valide pas la distribution vers un fournisseur email externe |

Point Swagger restant : certains sélecteurs de documentation individuelle peuvent annoncer un nom de conteneur inaccessible au navigateur. Le catalogue **Application complète** utilise l’adresse Gateway correcte. Ce défaut d’URL est distinct d’un refus Keycloak.

## 4. Synchrone et asynchrone

**Synchrone HTTP/REST :** le service appelant attend une réponse HTTP. OpenFeign est le client utilisé côté Spring. MS5, écrit en Python, passe par un composant Java `execution-feign`. MS6 utilise son propre client HTTP ; il ne faut pas appeler tous les appels REST « OpenFeign ».

Exemples validés : MS3 → MS2 pour le propriétaire du hackathon ; MS5 → MS3 pour les tests ; MS5 → MS6 pour transmettre le score ; MS7 → MS1 pour récupérer le profil du candidat.

**Asynchrone RabbitMQ :** le producteur publie un message, puis un consumer le traite indépendamment. Un HTTP **202** sur la route de publication confirme l’acceptation/publication, pas la fin de l’exécution. Il faut vérifier le résultat persistant et la notification finale.

Le déclenchement MS4 → MS5 utilise RabbitMQ en configuration actuelle. Les appels suivants vers MS4/MS3/MS6 restent synchrones. Les outbox et les planificateurs permettent des reprises ; cela ne constitue pas une garantie universelle d’exécution « exactement une fois ». Une file vide après traitement est normale ; les compteurs et les résultats démontrent la consommation.

Le mail de recrutement est envoyé par un scheduler MS7 via SMTP. La notification d’exécution RabbitMQ et l’email Mailpit sont deux mécanismes distincts.

## 5. Relations entre les services

| Émetteur | Destinataire | Communication et fonction |
|---|---|---|
| MS2 Hackathon | MS1 | Feign : vérifier l’organisateur, résoudre un utilisateur pour une invitation |
| MS3 Problèmes | MS2 | Feign : existence et propriétaire du hackathon |
| MS3 Problèmes | RabbitMQ | Événements problem.created/updated/deleted avec outbox |
| MS4 Soumission | MS2 et MS3 | Feign : inscription, chef/membres de l’équipe, problème et langage |
| MS4 Soumission | RabbitMQ → MS5 | Déclenchement asynchrone de l’exécution ; alternative REST prévue par configuration |
| MS5 Exécution | MS4, MS3 et MS6 | Via le composant OpenFeign : code/statut, cas de test, score ; lecture MS2 disponible pour le contexte |
| MS5 Exécution | RabbitMQ | Publication des résultats execution.completed/failed ; suivi durable des notifications |
| MS6 Classement | MS3 | HTTP : points du problème |
| MS6 Classement | MS2 | HTTP avec compte de service : clôture, inscription, équipe et membres |
| MS6 Classement | MS7 | HTTP authentifié : participations après validation, repris par outbox |
| MS6 Classement | RabbitMQ | Événements de score et de validation |
| MS7 Talent | MS6 | Feign : filtre top équipes/résolveurs |
| MS7 Talent | MS1 puis SMTP | Feign authentifié : profil/email ; envoi du contact vers Mailpit |

```mermaid
flowchart LR
    M2[MS2 Hackathon] -->|Feign| M1[MS1 Utilisateurs]
    M3[MS3 Problèmes] -->|Feign| M2
    M4[MS4 Soumissions] -->|Feign| M2
    M4 -->|Feign| M3
    M4 -->|publie| Q[RabbitMQ]
    Q -->|execution.requests| M5[MS5 Exécution]
    M5 -->|via OpenFeign| M4
    M5 -->|via OpenFeign| M3
    M5 -->|via OpenFeign : score| M6[MS6 Classement]
    M6 -->|HTTP : contrôles| M2
    M6 -->|HTTP : points| M3
    M6 -->|HTTP : participations| M7[MS7 Talent]
    M7 -->|Feign : filtres| M6
    M7 -->|Feign authentifié| M1
    M7 -->|SMTP| Mail[Mailpit]
```

## 6. Avancement estimé par microservice

Les fourchettes ci-dessous estiment la **préparation du backend à une soutenance locale**, selon cinq axes : fonctions métier principales, persistance, sécurité, communications, vérification/documentation. Elles reposent sur le code et les parcours examinés, avec une incertitude ; ce ne sont ni des pourcentages de couverture, ni un calcul exhaustif des exigences, ni une validation de production. Un cahier des charges détaillé et une recette complète sont nécessaires pour un chiffre objectif.

| MS | Estimation indicative | Ce qui est démontré | Reste à compléter ou vérifier |
|---|---:|---|---|
| MS1 Utilisateurs | 75–85 % | Profils persistants, JWT/audience, lectures MS2/MS7 authentifiées | Recette complète des rôles, des opérations utilisateur/entreprise et des cas négatifs |
| MS2 Hackathon | 80–90 % | Création propriétaire, équipe avec UUID/sub, inscription, cycle de statut et lectures de service | Recette complète invitations/acceptation ; migration des anciens propriétaires et chefs ; panne MS1 |
| MS3 Problèmes | 90–95 % | Problèmes/tests, propriétaire par sub, tests cachés, PostgreSQL, événements, 5 tests | Cas de panne/reprise plus larges et traitement explicite des anciens hackathons sans sub |
| MS4 Soumissions | 85–90 % | Contrôles nouvelle MS2, création réelle, RabbitMQ, lecture source et statut final | Recette complète de la meilleure exécution, des accès et des fallbacks en panne ; code non modifié dans la correction |
| MS5 Exécution | 90–95 % | Exécution isolée, Feign, RabbitMQ, résultat MySQL, score, notifications/reprises, 29 tests | Élargir les scénarios Java, limites de ressources, concurrence, charge et panne complète |
| MS6 Classement | 90–95 % | Meilleur score, rang, gel, contrôle MS2, livraison MS7, PostgreSQL et test d’intégration | Départages selon le cahier des charges, charge et reprise après coupure prolongée |
| MS7 Talent | 90–95 % | Portfolio/visibilité, filtres MS6, recrutement, OAuth MS1, email reçu, 9 tests | Pannes prolongées MS1/SMTP, verrouillage/concurrence, recette complète des filtres et droits |

Le backend permet la démonstration principale ; le frontend existant reste un outil de démonstration/lecture, pas une validation exhaustive d’une application utilisateur finale.

## 7. Points restant à traiter avant une validation complète

1. Les anciennes lignes MS2 ne portent pas toutes organisateurSub/chefSub. La migration de compatibilité a conservé les données et permis les nouvelles créations ; elle n’a pas inventé de propriétaires pour l’historique. Une sauvegarde MS2 préalable est disponible localement, hors Git.
2. Harmoniser les URLs des documentations individuelles et les imports Config Server.
3. Exécuter une recette de panne et de charge, ainsi que les cas négatifs sur tous les rôles. Les fallbacks annotés ne sont pas validés simplement parce que le parcours normal réussit.
4. Nettoyer les imports inutilisés et recharger Maven dans l’éditeur ; conserver les champs et méthodes réellement utilisés par les frameworks.
5. Faire relire et publier les corrections locales MS3/MS7/configuration lorsqu’elles seront approuvées. Aucun secret local n’est présent dans les fichiers destinés à Git.

La preuve principale est le même identifiant de soumission retrouvé dans MS4, MS5, le score MS6 et la notification RabbitMQ, puis la même participation dans MS7 et l’email local. Eureka et les seuls boutons Swagger ne suffisent pas à établir cette preuve.

## Mise à jour après nettoyage

La correction Gateway des serveurs OpenAPI est maintenant implémentée pour les sept documentations individuelles ; les requêtes restent sur l’origine Gateway. La liste détaillée des écarts fonctionnels et recettes restantes figure dans [reste-a-faire-par-microservice.md](reste-a-faire-par-microservice.md), notamment suspension/provisioning MS1, règlement MS2, règles de publication/gel MS3 et accès visiteur/consentement MS7. Cette liste est plus précise que les anciennes fourchettes indicatives.
