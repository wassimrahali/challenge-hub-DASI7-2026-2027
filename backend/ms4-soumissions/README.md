# MS4 — Soumissions

## Contrôle des soumissions

POST /api/soumissions exige un utilisateur avec userId numérique. En mode normal, Spring Security exige le rôle PARTICIPANT. Avant l’enregistrement, MS4 consulte MS2 pour vérifier que le hackathon est EN_COURS, que l’inscription appartient à ce hackathon et à l’équipe demandée, et que le participant figure parmi les membres de cette équipe. MS3 confirme le hackathon du problème et ses langages acceptés.

Les deux contrats MS2 requis sont GET /api/inscriptions?equipeId= et GET /api/equipes/{equipeId}/membres. Une inscription doit inclure hackathonId et equipeId. Un membre doit inclure utilisateurId ou userId. Un service absent ou un contrat non disponible donne 503 et aucune soumission n’est enregistrée. Une inscription incompatible ou un participant hors équipe donne 403.

## Accès interne depuis MS5

MS5 envoie X-Internal-Token sur GET /api/soumissions/{id} et PATCH /api/soumissions/{id}/statut. SOUMISSION_INTERNAL_TOKEN doit contenir la même valeur dans MS4 et le client MS5. Les jetons Keycloak portant le rôle MS5 ou ADMIN sont également acceptés. L’ancienne option SOUMISSION_INTERNAL_ALLOW_MS5_WITHOUT_TOKEN a été supprimée. Les auteurs, coéquipiers et organisateurs conservent leurs droits de lecture.

## Tests

Depuis la racine, docker build --target tests backend/ms4-soumissions exécute les tests dans Docker. Avec Java 17, mvn -f backend/ms4-soumissions/pom.xml test lance la même suite. Elle couvre l’équipe, l’inscription, les droits internes, la publication RabbitMQ et le plafond de tentatives.

Le profil dev utilise des clients simulés : hackathon 1, participant 1 et équipe demandée. Les vérifications de création restent actives sur ces données. Le profil normal utilise les services réels et Keycloak.

## Authentification Swagger et appels internes

En profil normal, toutes les routes métier exigent un JWT utilisateur, sauf les lectures par ID et callbacks de statut qui acceptent aussi le secret interne MS5. Un appel anonyme, même avec un ID inconnu, est refusé avant d'interroger la base. Les contrôles métier de propriétaire, chef et rôle restent actifs après cette première vérification.

Swagger natif : `http://localhost:8084/swagger-ui/index.html` -> Authorize -> Keycloak, client `challengehub-swagger`, secret vide, scope `openid`. Le schéma déclare aussi Bearer pour un access token déjà obtenu. Les deux options sont alternatives. Le secret interne n'est pas une méthode de connexion utilisateur.

Le profil `dev` simule une identité et ne représente pas la sécurité de la soutenance ; utiliser le profil normal. Les tests `SecurityBoundaryTests` vérifient les refus anonymes, les mauvais rôles et le maintien des deux noms de header interne MS5.
