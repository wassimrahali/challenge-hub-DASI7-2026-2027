# MS4 — Soumissions

## Accès interne depuis MS5

MS5 peut envoyer `X-Internal-Token` sur `GET /api/soumissions/{id}` et
`PATCH /api/soumissions/{id}/statut`. Configurez `SOUMISSION_INTERNAL_TOKEN`
avec la même valeur dans MS4 et MS5 pour authentifier ces appels. Les jetons
Keycloak portant le rôle `MS4` ou `ADMIN` sont également acceptés.

Si MS5 ne peut pas envoyer de jeton, MS4 peut autoriser ces appels sans
authentification avec `SOUMISSION_INTERNAL_ALLOW_MS5_WITHOUT_TOKEN=true`.
Cette option est désactivée par défaut (`false`) et ne doit être activée que
si MS4 est isolé sur un réseau interne de confiance : elle autorise les appels
sans jeton à lire le code et à modifier le statut des soumissions.