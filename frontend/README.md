# Frontend — Démonstration des communications

Interface locale légère, sans dépendance npm à installer. Node.js 20 ou supérieur.

```sh
npm --prefix frontend start
```

Ouvrir http://localhost:3000. Le serveur écoute uniquement sur 127.0.0.1.

1. Cliquer **Vérifier le parcours réel**.
2. Keycloak ouvre le client public `execution-swagger` avec PKCE. Se connecter
   avec `organisateur-demo` ; mot de passe local dans `infrastructure/.env`, clé
   `DEMO_ORGANISATEUR_PASSWORD`. Aucun secret client à saisir.
3. Le frontend vérifie le scénario de `documentation/technical/demo-communications.json` :
   problème et inputs visibles, meilleur score/rang, portfolio et candidature CONTACTE.
4. **Voir la réponse API** affiche les réponses JSON réellement reçues et les temps
   de lecture. Les liens Swagger permettent de tester les opérations complètes.

Il s’agit d’un rejeu visuel en **lecture seule** d’un scénario déjà exécuté, pas
d’une nouvelle création de problème, validation de classement ou émission d’email.
Le filtrage des candidats appelle réellement MS7 → MS6. Les autres lectures
constatent les écritures initiales en PostgreSQL/MongoDB.

Le token reste en mémoire dans la page. Seuls le state et le vérificateur PKCE
éphémères passent par sessionStorage puis sont supprimés au retour OAuth. Après
rechargement de la page ou expiration du token, se reconnecter. Aucun mot de passe
ni secret du fichier `.env` n’est servi au navigateur.

Le proxy `server.mjs` accepte uniquement GET et des destinations fixes MS2, MS3,
MS5, MS6, MS7. Il transmet le Bearer JWT ; chaque backend conserve sa vérification
d’audience et de rôle. Un utilisateur sans droit ne peut pas afficher un portfolio
privé. Cette interface est une démonstration locale, pas le portail métier complet.

```sh
npm --prefix frontend run check
```

[Étapes Swagger et JSON](../documentation/technical/communications-completes-swagger.md).
