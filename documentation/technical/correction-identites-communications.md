# Communications après alignement des identités

## Corrections

MS3 décode l’UUID MS1 `organisateurId` et contrôle la propriété avec `organisateurSub` comparé au `sub` du JWT. Un ancien claim numérique ne donne pas de droit. Les hackathons historiques sans propriétaire Keycloak ne sont pas attribués automatiquement à un compte.

MS7 utilise un client Feign authentifié uniquement pour les lectures MS1. Le compte `talent-ms1` a l’audience `user-service`, aucun rôle administrateur, ni connexion navigateur. Le token client_credentials est mis en cache avec une marge de renouvellement ; les échecs d’obtention restent repris par le planificateur de mail. La journalisation BASIC n’affiche aucun jeton.

Le script `infrastructure/keycloak/scripts/configure-communication-clients.py` utilise les identifiants administrateur du `.env` local. Il prépare le client MS7, complète le client/rôle MS4 si absent, applique les audiences prévues par le realm versionné aux clients concernés et enregistre les secrets réels MS4/MS7 dans le `.env` ignoré par Git. Il ne réinitialise ni comptes ni mots de passe.

```sh
python infrastructure/keycloak/scripts/configure-communication-clients.py
docker compose -f infrastructure/docker-compose.yml config --quiet
```

Python doit disposer de `httpx`. Les secrets doivent correspondre au Keycloak local ; ne pas copier ceux d’une autre installation.

## Compatibilité de l’ancienne base MS2

Aucun fichier source MS2 ou MS4 n’a été modifié. Leurs versions de main ont été reconstruites pour tester les vrais nouveaux contrats.

La base MS2 existante contenait des équipes de l’ancien modèle. Hibernate n’avait pas pu ajouter `chef_sub NOT NULL` à ces lignes, et l’ancien `hackathon_id NOT NULL` empêchait toute création avec la nouvelle entité. Une sauvegarde préalable est conservée localement dans `/tmp/ch-hackathon-before-rebuild.dump` (hors Git, à copier ailleurs si nécessaire pour la conserver).

La migration de compatibilité suivante a été appliquée dans une transaction, sans suppression de lignes :

```sql
ALTER TABLE equipes ADD COLUMN IF NOT EXISTS chef_sub varchar(255);
ALTER TABLE equipes ALTER COLUMN hackathon_id DROP NOT NULL;
```

`chef_sub` reste nullable pour les anciennes équipes dont le chef Keycloak est inconnu ; les nouvelles équipes le reçoivent via l’API MS2. Les anciennes propriétés doivent être régularisées explicitement avant de réutiliser leurs parcours d’écriture. La nouvelle relation équipe/hackathon est portée par les inscriptions.

## Résultat après reconstruction

Le fichier `verification-communications-apres-pull.json` conserve les identifiants et résultats de la vérification :

- Nouvelle MS1 : requête anonyme refusée, JWT accepté.
- Nouvelle MS2 → MS1 : création du hackathon avec UUID et propriétaire Keycloak.
- MS3 → MS2 : création du problème/tests et lecture propriétaire réussies ; exemple caché absent des exemples publics.
- MS5 → MS3 : évaluation isolée ACCEPTED.
- Nouvelle MS4 → RabbitMQ → MS5 → Feign MS4/MS3 → MS6 : exécution persistée, 100 %, score transmis et notification RabbitMQ envoyée.
- MS6 → MS2 par compte de service → MS7 : classement validé et participation MongoDB créée.
- MS7 → MS6 : filtrage top/résolveurs réussi.
- MS7 → MS1 protégée → SMTP local : candidature CONTACTE et message du hackathon reçu dans Mailpit.

Le test a créé le hackathon 10, le problème 7 et l’équipe 4. Le hackathon est désormais clôturé et validé. Ces identifiants servent à la consultation, pas à une nouvelle soumission.

Tests exécutés : 5 tests MS3 et 9 tests MS7, sans échec. Les nouveaux tests couvrent l’autorisation par sujet Keycloak et l’obtention/cache/reprise des tokens de service.
