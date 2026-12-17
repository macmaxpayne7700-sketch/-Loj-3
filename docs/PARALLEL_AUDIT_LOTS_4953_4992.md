# Groupe 4953–4992 — isolation des comptes et pièces jointes en attente

## Périmètre
Audit de l'isolation locale entre profils de jeu et comptes Supabase : ownership des profils, tâches WorkManager, changement de profil, déconnexion, propositions d'amélioration et pièces jointes conservées pour une nouvelle tentative.

## Protections déjà confirmées
- `ProfileOwnershipStore` conserve un registre durable par `profileId`; les profils liés à un compte ne peuvent être synchronisés que par ce compte.
- `CloudProfileAutoSyncWorker` reçoit un identifiant de compte attendu, vérifie la session avant le travail et avant l'écriture, puis filtre les profils avec `ownership.canSync(profileId, expectedUserId)`.
- Le changement de profil invalide les autosauvegardes en attente et recharge les données du profil cible, dont `gorillaRuns`.
- Les profils locaux et leur progression Coach restent stockés par identifiant de profil; la déconnexion ne supprime pas les données de jeu locales, conformément au comportement produit existant.

## Défaut corrigé : photo de proposition non liée à son compte
Les photos en attente de téléversement étaient stockées dans un fichier local et référencées par deux préférences globales à l'installation : identifiant de proposition et MIME. Aucun identifiant du compte propriétaire n'était enregistré. Après déconnexion puis connexion à un autre compte, l'écran pouvait recharger les octets et proposer une nouvelle tentative sous la session courante. Les contrôles serveur d'appartenance limitaient l'impact, mais la rétention locale et la tentative inter-comptes n'étaient pas correctement isolées.

### Correction
1. Ajout de `pending_idea_photo_owner_id` dans les métadonnées locales.
2. Le fichier et les métadonnées ne sont restaurés que si la session courante correspond au compte propriétaire.
3. Les anciennes pièces jointes sans propriétaire vérifiable sont supprimées de manière conservatrice; elles ne sont pas réattribuées au compte connecté.
4. Le bouton de nouvelle tentative revérifie l'identité de session juste avant l'appel réseau.
5. L'envoi initial vérifie que le compte n'a pas changé, enregistre le propriétaire durablement avant de tenter l'upload et n'effectue pas l'upload si la sauvegarde locale ou la vérification d'identité échoue.
6. La déconnexion supprime le fichier d'attente et les trois métadonnées dans un commit durable, après suppression locale de la session.
7. Le succès d'upload et les chemins d'échec nettoient aussi la métadonnée propriétaire.

## Tests ajoutés
`PendingAttachmentAccountIsolationTest.kt` vérifie le câblage :
- liaison du fichier au compte authentifié;
- refus de recharger/réessayer sous un autre compte;
- suppression du fichier et des métadonnées pendant signOut;
- changement de profil de jeu charge l'historique du profil cible et invalide les autosaves en attente.

Les tests sont écrits mais non exécutés conformément à la consigne d'attendre la fin de tous les groupes.

## Vérifications et limites
- Relecture GitHub du code modifié et du test après publication.
- Contrôles statiques ciblés : propriétaire requis, comparaison à la session courante, suppression des métadonnées et du fichier à la déconnexion.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Les données de jeu locales ne sont pas supprimées à la déconnexion; seule la pièce jointe temporaire de proposition est nettoyée.

## Commits
- Liaison initiale au propriétaire : `26849b3a58c314e1e1735c672be764303dcd6b64`
- Contrôle avant upload et retry : `a061e757f78383880971fcf2eccaa4338796e1a9`
- Nettoyage au signOut : `bed30a35df92eb1276ae5b6629839c22c000a9ca`
- Tests : `c6603aba6fadcf108d4bc06a899fd38ec9abaf4a`
- Nettoyage du propriétaire sur échec de sauvegarde : `40988b20ca3f484aa4573dc96fb5667b2b3e7847`
