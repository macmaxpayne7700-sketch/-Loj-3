# Lots 110–114 — restauration, autosauvegarde et jetons FCM

Branche : `android/rebuild-from-main`. Audit statique ciblé ; aucune exécution de tests, compilation, workflow Actions ou APK.

## Lot 110 — restauration d'un profil cloud
- **FAIT / CONFIRMÉ** : restauration bloquée si le stockage local est en erreur ou si une analyse/capture est en cours.
- **FAIT / GARDE-FOU** : profil existant remplacé par identifiant, les autres profils locaux sont conservés ; les URI d'images reçues du cloud sont ignorées et seules les URI locales rattachées à un identifiant d'analyse identique sont réutilisées.
- **FAIT / GARDE-FOU** : propriétaire cloud vérifié sous verrou de session, puis écritures profil + registre de propriété dans le même commit SharedPreferences.
- **FAIT / GARDE-FOU** : sauvegardes automatiques suspendues durant la restauration ; génération autosave invalidée avant et après l'opération.
- **À FAIRE** : tester interruption processus entre validation propriétaire et commit, et restauration sur profil contenant des images locales/analyses supprimées.

## Lot 111 — échec de rechargement après import ZIP
- **FAIT / CONFIRMÉ** : après import ZIP réussi mais relecture du profil impossible, l'autosauvegarde reste volontairement suspendue ; le message demande de fermer et relancer l'application. Cela empêche un ancien état mémoire d'écraser l'archive restaurée.
- **FAIT / CONFIRMÉ** : même politique sur restauration locale et cloud ZIP.
- **À FAIRE** : test instrumenté du scénario « commit archive réussi, décodage UI échoué » ; vérifier au redémarrage que l'archive est bien relue et que la reprise autosave est sûre.
- **NON MODIFIÉ** : ne pas réactiver automatiquement l'autosave dans ce chemin sans preuve que l'état mémoire correspond au stockage restauré.

## Lot 112 — sérialisation des autosauvegardes
- **FAIT / CONFIRMÉ** : générations profil et routines sont allouées sous le verrou exclusif ; une écriture ancienne ne peut pas obtenir une nouvelle génération après invalidation pendant l'import.
- **FAIT / CONFIRMÉ** : sauvegarde profil capture l'identifiant actif avant le dispatch IO et vérifie la génération avant commit.
- **À FAIRE** : test concurrent déterministe (autosave déjà planifié, import, changement de profil, reprise) et test d'échec commit.

## Lot 113 — changement de compte et jeton FCM
- **FAIT / CONFIRMÉ** : l'enregistrement FCM vérifie la session, rafraîchit le jeton d'accès et utilise un mutex dédié ; la déconnexion prend le même mutex avant de supprimer le jeton de l'ancien compte, puis efface durablement la session locale.
- **FAIT / CONFIRMÉ** : si l'enregistrement attend derrière une déconnexion, il rafraîchit la session après obtention du mutex ; il ne réutilise donc pas le jeton de l'ancien compte.
- **RISQUE RÉSIDUEL À TESTER** : callback Firebase asynchrone, déconnexion/reconnexion rapide et double événement `onNewToken`. L'ordre mutex protège les appels serveur, mais il manque un test de concurrence au niveau de `FcmPushManager`.
- **À FAIRE** : tests instrumentés A→signOut→B et token renouvelé pendant changement de compte ; vérifier qu'aucun token ne reste attaché au mauvais utilisateur.

## Lot 114 — notifications et langue de secours
- **FAIT / CONFIRMÉ** : Android ne lit pas le titre/corps du push ; il fabrique un message générique à partir de la langue du profil actif. L'identifiant de message sert uniquement à ouvrir l'inbox.
- **ÉCART CONFIRMÉ** : le fallback Android couvre six langues et renvoie le français pour IT/JA/KO ; cela suit le constat précédent que ces langues ne sont pas encore activées dans `AppLanguage`.
- **À FAIRE** : synchroniser les neuf langues uniquement lorsque les traductions complètes seront disponibles ; tests de changement de profil/langue et payload minimal.

## Bilan
- **FAIT / AUDITÉ** : restauration cloud et ZIP, protection contre l'écrasement par autosave obsolète, verrouillage des jetons FCM et absence de texte sensible dans les push.
- **À FAIRE** : tests de panne/reprise ZIP, tests de concurrence autosave et FCM, couverture IT/JA/KO coordonnée.
- **NON EXÉCUTÉS** : tous les tests et builds.
- Aucune donnée utilisateur, archive, capture, session, token, compte ou donnée Supabase modifié/supprimé.
