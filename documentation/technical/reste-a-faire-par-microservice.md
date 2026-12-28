# Ce qui reste pour déclarer le backend terminé

Référence : cahier des charges du dépôt, sections 5, 7, 9 et 11, ainsi que le code actuel. La notion de « 100 % » signifie ici toutes les exigences convenues implémentées et leur recette acceptée ; ce n’est pas une estimation à partir des warnings ou du nombre de tests. Les anciennes fourchettes du rapport restent indicatives, et non des scores calculés.

## Docker : pourquoi 18 conteneurs ?

Le projet Compose est déjà le groupe global `challengehub`. Il n’a pas besoin d’un conteneur qui contiendrait tous les autres.

| Groupe | Conteneurs permanents | Nombre |
|---|---|---:|
| Services métier | MS1, MS2, MS3, MS4, MS5, MS6, MS7 | 7 |
| Client Java de MS5 | execution-feign, pour utiliser OpenFeign depuis MS5 Python | 1 |
| Infrastructure Spring | Eureka, Config Server, API Gateway | 3 |
| Authentification | Keycloak, sa base PostgreSQL | 2 |
| Bases métier | PostgreSQL, MySQL, MongoDB | 3 |
| Messages | RabbitMQ | 1 |
| Réception email locale | Mailpit | 1 |
| **Total permanent local** | | **18** |

Le même serveur PostgreSQL héberge plusieurs bases métier distinctes ; les MS ne partagent pas leurs tables métier. Les runners MS5 sont des conteneurs jetables supplémentaires pendant les évaluations. Les images de test ne sont pas des conteneurs permanents : un test peut se lancer dans un conteneur temporaire puis le supprimer.

Dans Docker Desktop, réduire le groupe `challengehub` donne la vue globale. Depuis le terminal :

```sh
docker compose -f infrastructure/docker-compose.yml ps
docker compose -f infrastructure/docker-compose.yml --profile services up -d --build
```

Regrouper tous les processus dans un unique conteneur supprimerait l’autonomie de déploiement des microservices et ne remplace pas Compose. Aucun conteneur supplémentaire n’a été ajouté pour donner artificiellement une vue globale.

## MS1 — Utilisateurs

**Fonctions présentes :** profils, inscription métier, validation entreprise, JWT/audience, restrictions de modification.

**Écarts identifiés :**

- EF-A1 : ajouter la suspension administrative d’un compte et définir son effet sur les connexions/actions. Le statut existe dans le modèle, mais aucun parcours API de suspension n’a été trouvé.
- Fiche MS1 : finaliser l’inscription liée à Keycloak. Le service enregistre le profil et l’identifiant Keycloak fourni ; il ne crée pas actuellement le compte/rôle Keycloak ni ne provisionne automatiquement le claim administré `ms1_user_id`.

**Recette à compléter :** validation/refus entreprise, doublons, droits d’accès, cohérence profil/Keycloak et panne de provisioning. Une inscription dans PostgreSQL ne prouve pas à elle seule qu’un utilisateur peut se connecter.

## MS2 — Hackathon

**Fonctions présentes :** cycle des statuts, équipes, invitations/acceptation, inscription, contrôle de l’organisateur via MS1 et identité sub/UUID.

**Écarts identifiés :**

- EF-P3 : stocker le règlement, sa version, l’acceptation à l’inscription et la clause d’utilisation des solutions. Ces données ne sont pas présentes dans les DTO/entités examinés.
- Réappliquer les contraintes de taille/composition lorsqu’une invitation est acceptée après inscription. Le contrôle actuel de taille est effectué à l’inscription ; `EquipeService.accepter` ajoute ensuite le membre sans revalidation des hackathons liés.
- Terminer la migration des anciens organisateurSub/chefSub. La migration de compatibilité préserve les lignes, mais ne déduit pas l’identité historique des propriétaires.

**Recette à compléter :** invitations concurrentes, changement de composition après démarrage, participation seule selon règlement, modération ADMIN et panne MS1. L’import Config Server codé vers localhost reste aussi à harmoniser.

## MS3 — Problèmes

**Fonctions présentes :** CRUD des problèmes et tests, propriétaire par sub, tests cachés, limites/langages/points, outbox RabbitMQ.

**Écarts identifiés :**

- EF-P4 : appliquer une règle de publication liée au statut du hackathon. Les GET actuels renvoient le problème sans vérifier que l’épreuve a commencé.
- Exigence d’équité : figer les tests, poids, points et limites au lancement, ou définir un versionnement explicite. Le contrôle d’écriture actuel vérifie le propriétaire, pas la phase de l’épreuve.
- Migrer explicitement les anciens hackathons sans organisateurSub avant de réutiliser leur parcours d’écriture.

**Recette à compléter :** indisponibilité MS2/RabbitMQ, reprises de l’outbox et confidentialité sur tous les endpoints. Les tests existants ne remplacent pas une recette complète en panne réelle.

## MS4 — Soumissions

**Fonctions présentes :** contrôles MS2/MS3, chef/membres, stockage MongoDB, déclenchement RabbitMQ ou REST, statut et API des meilleures solutions.

**À clarifier :** l’implémentation réserve l’envoi au chef d’équipe alors que EF-P5 est formulé pour le participant. Valider cette règle avec l’équipe/enseignant ; ce n’est pas à changer implicitement.

**Recette à compléter :** meilleures solutions avec plusieurs équipes, code visible seulement aux acteurs autorisés, conservation de la soumission si MS5/RabbitMQ tombe, reprise sans doublons, activation effective des fallbacks et mesure du délai d’enregistrement inférieur à une seconde. Il s’agit de validations restantes, pas de fonctions déclarées absentes sans preuve.

**Nettoyage restant :** retirer les imports réellement inutiles lorsque la modification de MS4 sera autorisée ; conserver les méthodes fallback référencées par annotation. Aucun code MS4 n’a été modifié lors du nettoyage courant.

## MS5 — Exécution

**Fonctions présentes :** Python/Java, exécution Docker isolée, verdicts, score pondéré, MySQL, OpenFeign, RabbitMQ, notifications, reprise du score et API des meilleurs résultats.

**Contrat à harmoniser :** le cahier emploie `TIME_LIMIT_EXCEEDED` alors que le code expose `TIMEOUT`. Choisir le contrat final et aligner documentation/consommateurs avant une modification incompatible.

**Recette à compléter :** parcours Java réel complet, erreur de compilation, timeout, limite mémoire, sortie excessive, poids inégaux, requêtes concurrentes sur une même soumission, panne MS4/MS3/MS6 et retour après redémarrage. Mesurer la cible de verdict simple en moins de dix secondes. Les 29 tests et le parcours réel Python démontrent une partie de ces propriétés, pas toutes en conditions réelles.

L’accès au Docker socket du processus orchestrateur doit rester protégé ; les options d’isolation du runner ne constituent pas une certification de sécurité de tout l’hôte.

## MS6 — Classement

**Fonctions présentes :** meilleur pourcentage par équipe/problème, points, rang, départage temporel, validation/gel, contrôles MS2, outbox et livraison MS7.

**Recette à compléter :** départage réel entre plusieurs équipes à égalité, simultanéité score/validation, rejeu idempotent après gel, panne prolongée MS2/MS7/RabbitMQ et livraison après redémarrage. Le SQL implémente déjà un départage : il ne faut pas le présenter comme une fonction manquante.

**Maintenance :** formaliser les migrations PostgreSQL plutôt que dépendre uniquement des CREATE TABLE au démarrage et automatiser le test PostgreSQL dans une base dédiée en CI. Les fichiers Jest vides ne sont pas des tests ; le test réellement exécuté est `test/classement.integration.cjs`.

## MS7 — Talent

**Fonctions présentes :** portfolio privé/visible, compétences/badges, participations, filtres MS6, présélection, suivi, OAuth MS1, SMTP et reprises.

**Écarts identifiés :**

- EF-V2 : la consultation des portfolios publics par un visiteur n’est pas implémentée de bout en bout. La Gateway permet le GET, mais MS7 exige une authentification et son contrôleur restreint la consultation au propriétaire/ADMIN/recruteur. Prévoir une vue publique limitée, sans exposer les portfolios privés.
- Consentement : revérifier la visibilité/autorisation au moment d’une reprise email si le candidat l’a retirée entre présélection et envoi. Le scheduler actuel lit le profil MS1 et envoie, sans relire le consentement du portfolio.

**Règle à confirmer :** l’unicité actuelle de candidature porte sur candidat + hackathon, indépendamment de l’entreprise. Si plusieurs entreprises peuvent contacter le même candidat pour le même événement, inclure l’entreprise dans la règle et migrer l’index ; sinon documenter explicitement la limitation.

**Recette à compléter :** accès public/privé, retrait du consentement, panne MS1/SMTP, reprises concurrentes et absence de doublons email. La réception Mailpit confirme le SMTP local ; une livraison externe doit être testée séparément si elle est demandée.

## Conditions communes de clôture

- Rejouer une recette automatisée basée sur les références EF du cahier, avec rôles positifs/négatifs et scénario multiéquipes.
- Conserver les données entre redémarrages et tester des migrations à partir d’une ancienne base.
- Vérifier les endpoints internes depuis la Gateway et le réseau de déploiement ; les ports locaux publiés ne constituent pas un cloisonnement de production.
- Harmoniser les contrats réels (UUID/sub, verdicts, objets d’inscription) et les exemples Swagger.
- Distinguer backend prêt à démontrer et application frontend finale. Le frontend actuel sert principalement à observer les communications.

## Nettoyage effectué dans cette intervention

- Retrait de l’import inutilisé Positive dans MS7.
- Documentation et annotations ciblées des trois champs persistés par réflexion MongoDB ; les champs sont conservés.
- Correction Gateway des serveurs OpenAPI Docker : les sept définitions individuelles annoncent maintenant `/`, sans surcharge de serveur par chemin/opération. Le test de catalogue vérifie ce comportement.
- Ajout de CONFIG_SERVER_URL à l’environnement Spring partagé pour les applications qui utilisent déjà ce placeholder. MS2 conserve son import source codé localhost : il n’a pas été modifié.
- Aucun regroupement artificiel des processus Docker, aucune suppression des données, aucune modification du code MS2/MS4, aucun push.
