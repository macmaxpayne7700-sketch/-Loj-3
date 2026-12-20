# Audit et fondation — lots 1033 à 1052

Date : 2026-12-15  
Branche : `android/rebuild-from-main`

## Livrable de cette série

Ajout de `CloudProfileSyncStatusStore.kt`, un stockage durable local de statut de synchronisation cloud, isolé par identifiant de profil et UUID du compte Supabase.

États définis : `QUEUED`, `SYNCING`, `SYNCED`, `CONFLICT`, `ERROR`.

Le stockage conserve uniquement :
- identifiant du profil ;
- UUID du compte propriétaire ;
- état ;
- date de mise à jour ;
- message d'état court.

Aucun jeton d'accès, jeton de renouvellement, payload de profil ou secret n'est stocké dans ce registre.

## Contrôles couverts par les lots

| Lot | Contrôle / décision |
|---:|---|
| 1033 | Création d'un store dédié aux statuts cloud, séparé des préférences d'authentification. |
| 1034 | Persistance via SharedPreferences avec commit synchrone vérifiable. |
| 1035 | Clé déterministe par identifiant de profil. |
| 1036 | Validation stricte du format d'identifiant de profil. |
| 1037 | Validation UUID du compte Supabase avant écriture/lecture. |
| 1038 | Association obligatoire du statut au compte propriétaire. |
| 1039 | Un statut d'un ancien compte n'est pas retourné pour le compte actuellement attendu. |
| 1040 | États distincts en attente et en cours. |
| 1041 | État synchronisé réservé à un appel explicite après succès serveur par le futur appelant. |
| 1042 | Conflit CAS distinct d'une erreur réseau. |
| 1043 | Message borné à 240 caractères. |
| 1044 | Horodatage persisté et borné à une valeur non négative. |
| 1045 | JSON corrompu : lecture fermée, aucun faux statut n'est retourné. |
| 1046 | Suppression ciblée d'un statut sans toucher aux autres profils. |
| 1047 | Tests Robolectric de persistance après recréation du store. |
| 1048 | Tests d'isolation entre deux UUID de comptes. |
| 1049 | Tests des transitions d'état, y compris conflit et erreur. |
| 1050 | Tests des données corrompues et identifiants invalides. |
| 1051 | Aucun secret ou payload cloud dans le format persisté. |
| 1052 | Limite explicitée : le store est créé mais pas encore raccordé à l'autosync, à la carte cloud ni à WorkManager. |

## Prochaine étape obligatoire

Raccorder les transitions à l'appel réel `syncGameAccountProfile` :
- après commit local : écrire `QUEUED` ;
- juste avant la requête : écrire `SYNCING` ;
- seulement après retour serveur positif : écrire `SYNCED` ;
- sur conflit CAS : écrire `CONFLICT` ;
- sur autre échec : écrire `ERROR`.

La carte cloud devra afficher uniquement un statut dont l'UUID correspond à la session active. Ensuite seulement, mettre en place WorkManager avec reconstruction du payload local au moment de l'exécution, validation de session/propriété et CAS.

## Limites de validation

Les tests ont été ajoutés mais ne sont pas exécutés. Aucun build, Lint, test global, Actions ou APK lancé. Aucun changement Supabase. Aucun test appareil. Le store n'est pas encore visible dans l'application car son intégration UI et autosync est réservée à la série suivante.
