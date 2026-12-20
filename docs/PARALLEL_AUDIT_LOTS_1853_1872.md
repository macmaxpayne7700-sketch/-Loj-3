# Groupe 1853–1872 — audit synchronisation cloud et fiabilité des captures

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Périmètre : sauvegarde cloud des profils, identité de session Supabase, stockage local coordonné, quarantaine de l'inbox capture.

## Résultat de l'inspection

### 1. Identité de compte pendant la synchronisation — protections présentes
- La sauvegarde multi-profils capture l'identifiant du compte au démarrage du lot.
- Chaque profil envoyé repasse par `refreshSession()` et vérifie que l'utilisateur authentifié est toujours celui du lot.
- Une vérification supplémentaire de la session est faite après l'écriture distante.
- Un changement de compte bloque le profil suivant ; un renouvellement de jeton pour le même compte reste autorisé.
- Les états de synchronisation sont cloisonnés par identifiant de profil ET UUID du compte.
- Les listes cloud sont vidées au changement de session avant d'afficher les données du nouveau compte.

### 2. Protection contre l'écrasement — protections présentes
- La sauvegarde légère vérifie que le profil local appartient explicitement au compte connecté.
- Les profils locaux sont lus sous le verrou commun avec les autosauvegardes et les imports.
- Les identifiants locaux dupliqués, invalides, les payloads trop volumineux et les données de progression incohérentes bloquent le lot avant le premier envoi.
- La création cloud utilise `ignore-duplicates` : une création concurrente ne devient pas un écrasement.
- La mise à jour existante utilise une comparaison de révision via `updated_at` ; zéro ligne modifiée est traité comme conflit.
- Aucun effacement de profil distant n'est effectué par cette synchronisation.

### 3. Automatisation cloud — manque confirmé
- Le composant `CloudPlayerProfileBackupCard` déclenche la synchronisation par une action utilisateur (« Envoyer les profils »).
- Son effet de session recharge les listes cloud ; il ne déclenche pas l'envoi des profils locaux.
- Le dépôt ne montre pas, dans ce parcours, de Worker/WorkManager qui mette automatiquement en file les profils après inscription ou connexion.
- **Conclusion : la sauvegarde cloud automatique dès l'inscription n'est pas encore réalisée par ce parcours.** La synchronisation manuelle ne doit pas être présentée comme automatique.
- À construire : file persistante par compte, déclenchement après inscription/connexion et après autosauvegarde, contraintes réseau, reprise après redémarrage, déduplication et contrôle d'identité avant chaque envoi. Conserver le bouton manuel comme commande « Synchroniser maintenant ».

### 4. Capture et récupération — protections présentes
- La quarantaine de l'inbox capture est versionnée, plafonnée en taille et en nombre d'entrées.
- La valeur source n'est supprimée/remplacée que si l'écriture atomique du journal réussit ; en cas de journal saturé ou corrompu non récupérable, la source est conservée.
- Les écritures d'autosauvegarde et les imports/exports partagent un verrou et des générations pour éviter qu'une ancienne sauvegarde différée écrase une restauration plus récente.

## Lots 1853–1872
- 1853–1858 : identité Supabase et changement de compte pendant les opérations cloud.
- 1859–1864 : états cloud isolés par compte et prévention des mélanges de profils.
- 1865–1868 : contrôle des créations/mises à jour concurrentes et absence d'écrasement silencieux.
- 1869–1872 : audit de la quarantaine capture et du verrouillage des sauvegardes locales.

## Actions restantes
1. Implémenter la synchronisation automatique via une file persistante WorkManager, sans supprimer le déclenchement manuel.
2. Ne lancer l'envoi qu'après confirmation de l'inscription/session et de l'appartenance de chaque profil au compte.
3. Reprendre les tâches après réseau indisponible ou redémarrage, avec identifiants stables et conflits explicites.
4. Ajouter des tests de worker, de changement de compte entre tâches et de reprise après arrêt.
5. Effectuer ensuite les essais réels multi-appareils et de restauration ZIP.

## Validation
- Inspection statique uniquement.
- Aucun test, build, lint, APK ou workflow GitHub Actions exécuté.
- Aucune donnée, table, règle RLS, compte ou archive Supabase modifié.
- `main` reste inchangée ; travail limité à `android/rebuild-from-main`.
