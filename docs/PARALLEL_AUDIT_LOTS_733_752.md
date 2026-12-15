# Groupe 733–752 — traçage du pipeline OCR et de la restauration

Branche : `android/rebuild-from-main`
HEAD de départ : `d5e6d3f9bbb47656a977b5312ac50c4f919c8a28`
Périmètre : audit statique ciblé. Aucun build, test, Lint, workflow ni APK lancé.

## Lots 733–742 — pipeline d'import

- **733 — Entrée durable** : `analyzeSingleUriInternal` réutilise le fichier privé déjà mis en file, évitant une deuxième copie pour chaque analyse.
- **734 — Analyse distante prioritaire** : le code appelle d'abord `repository.analyzeSharedScreenshot`.
- **735 — Repli local conditionnel** : l'OCR ML Kit/Tesseract et `parseLocalOcrText` ne sont exécutés que si l'analyse distante échoue.
- **736 — Réponse distante partielle** : une réponse distante réussie, même avec des champs vides, empêche actuellement l'exécution du parseur local. C'est un défaut de conception confirmé par le flux du code et une cause plausible des imports incomplets.
- **737 — OCR local** : la détection locale produit type de capture, puissance, ressources, héros, robots et éléments incertains.
- **738 — Catégorie** : le type local est obtenu par `ScreenRecognitionEngine.analyze(rawText)`; vérifier que cette classification correspond bien aux cinq catégories importables.
- **739 — Revue** : la revue reste suspendue à la confirmation explicite; la fusion intervient ensuite dans `mergeNewAnalysis`.
- **740 — Non-écrasement** : avant d'ajouter un complément local, conserver les valeurs distantes confirmées et ne pas transformer une donnée incertaine en donnée fiable.
- **741 — Déduplication** : réutiliser les règles canoniques existantes pour héros/robots/ressources au lieu de concaténer aveuglément les listes.
- **742 — Mémoire image** : `GeminiAssistantRepository.analyzeSharedScreenshot` lit actuellement tout le flux image en `ByteArray`, puis crée une chaîne Base64. Le pic mémoire peut être nettement supérieur à la taille du fichier; prévoir une limite/lecture bornée ou une stratégie d'envoi adaptée avant d'élargir les imports.

### Conclusion import

Le défaut concret confirmé est le caractère exclusif du choix « distant OU local ». Le bon correctif doit être « distant puis complément local si champs utiles manquants », avec fusion conservatrice, revue humaine maintenue et protection mémoire. Ce groupe n'a pas encore modifié le code de production : la règle de fusion doit être écrite et couverte par tests ciblés avant intégration.

## Lots 743–752 — profil Supabase et réinstallation

- **743 — Connexion** : la session est relue depuis le stockage sécurisé; le renouvellement valide le même identifiant utilisateur.
- **744 — Roster historique** : `syncPlayerProfile` écrit la ligne `player_profiles` avec nom, puissance, héros et résumé robots.
- **745 — Profils de jeu** : `fetchGameAccountProfiles(expectedUserId)` lit les profils du compte connecté depuis `game_account_profiles`.
- **746 — Synchronisation de profils** : `syncGameAccountProfile` vérifie l'identité de session et écrit un profil précis; la méthode n'est pas à elle seule une restauration automatique au démarrage.
- **747 — Attribution propriétaire** : le flux de restauration ZIP vérifie que le compte connecté correspond au propriétaire avant de committer le profil local.
- **748 — Compte / profil** : l'e-mail de session est affiché dans la carte de compte, mais il ne constitue pas un profil joueur récupéré.
- **749 — Hydratation après connexion** : aucune preuve trouvée dans le chemin audité que la liste `game_account_profiles` est automatiquement téléchargée et proposée après chaque connexion.
- **750 — Droit développeur** : le RPC `is_app_developer` existe dans le dépôt; le chargement global au démarrage et l'indépendance visuelle/fonctionnelle vis-à-vis du rang restent à confirmer.
- **751 — Données absentes** : une liste cloud vide doit être traitée comme « aucun profil cloud trouvé », et non comme autorisation d'effacer les profils locaux.
- **752 — Prochaine correction** : concevoir une hydratation explicite post-login, liée à l'UUID authentifié, avec choix du profil actif, erreurs visibles et aucune écriture destructive automatique.

### Conclusion compte

Les primitives de sauvegarde et de récupération existent, mais le flux d'hydratation automatique après connexion/réinstallation n'est pas démontré. Ne pas modifier RLS ou les rôles sans audit dédié; ne pas confondre rang d'alliance et privilège développeur.

## Statut du groupe

- Défaut OCR distant/local : confirmé par inspection statique.
- Complément local et fusion sûre : à implémenter dans le groupe suivant.
- Restauration automatique après connexion : à implémenter après conception non destructive.
- Tests/compilation/APK : non lancés, selon la consigne de fin de chantier.
