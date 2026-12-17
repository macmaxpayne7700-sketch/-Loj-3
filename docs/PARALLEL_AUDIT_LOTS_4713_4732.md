# Groupe 4713–4732 — audit des données locales, permissions et changement de compte

Date : 2026-12-17  
Branche : `android/rebuild-from-main`  
Nature : audit statique en lecture seule ; aucun correctif appliqué.

## Périmètre inspecté

- `android/app/src/main/AndroidManifest.xml`
- `android/app/build.gradle.kts`
- `data/SupabaseAuthRepository.kt`
- `data/CloudProfileAutoSyncWorker.kt`
- `ui/SupabaseAccountCard.kt`
- `ui/ImprovementRequestsScreen.kt`
- `ui/LandsOfJailApp.kt`
- `MainActivity.kt`
- utilitaires de nettoyage des captures et de coordination du stockage
- configuration Android et fichiers XML de ressources présents dans l'arbre Git.

## Résultats

### 1. Permissions et composants Android

- Permissions déclarées : INTERNET, PACKAGE_USAGE_STATS, FOREGROUND_SERVICE, FOREGROUND_SERVICE_SPECIAL_USE, FOREGROUND_SERVICE_MEDIA_PROJECTION et POST_NOTIFICATIONS.
- Aucune permission générale de lecture/écriture du stockage partagé, caméra, microphone, contacts ou localisation n'est déclarée dans le manifeste inspecté.
- Le manifeste documente explicitement l'absence d'AccessibilityService et d'injection d'entrées. La capture passe par une action explicite et le consentement MediaProjection.
- MainActivity est exportée pour le lancement et les intents de partage d'images. Les alias de lancement saisonniers sont exportés pour MAIN/LAUNCHER. L'activité de consentement de capture et les services applicatifs sont non exportés.
- Le manifeste ne déclare pas `usesCleartextTraffic=true` ni de configuration réseau autorisant HTTP en clair ; la valeur Android par défaut reste donc restrictive.
- Les seules entrées externes identifiées pour MainActivity sont le lancement et le partage explicite d'images. Le parcours de partage est traité comme une boîte de réception locale et les URI sont mises en file.

### 2. Sauvegarde Android, restauration et désinstallation

- `android:allowBackup="false"` est explicitement défini sur l'application.
- Aucun fichier `fullBackupContent` ou `dataExtractionRules` n'est référencé dans le manifeste inspecté.
- Cela désactive le mécanisme de sauvegarde Android classique pour l'application. L'audit statique ne permet pas de garantir le comportement de migration de données propre à chaque constructeur lors d'un transfert appareil-à-appareil ; ce point reste à contrôler sur appareils réels.
- Les fichiers privés de l'application (notamment `filesDir` et `cacheDir`) sont dans le bac à sable applicatif. Une désinstallation standard les supprime avec les préférences locales, mais les sauvegardes ZIP exportées volontairement hors de l'application et les archives cloud restent indépendantes et ne sont pas supprimées par cette désinstallation.

### 3. Session et changement de compte

- Les données de session sont stockées dans `loj_secure_auth_v1`; le payload JSON de session est chiffré AES/GCM et la clé est obtenue via Android Keystore.
- `signOut()` désinscrit le jeton FCM, tente la révocation distante, puis supprime durablement les champs locaux `iv` et `payload`. La révocation distante est volontairement best-effort en cas de réseau indisponible.
- L'écran de compte avertit explicitement que la déconnexion ne supprime pas les données de jeu locales.
- Les workers de synchronisation reçoivent uniquement un UUID de compte, jamais les jetons d'authentification, et vérifient que la session active correspond à cet UUID avant de synchroniser. Les contrôles sont également répétés pendant le traitement.
- Les travaux WorkManager d'un ancien compte ne sont pas annulés par la déconnexion. Ils restent identifiés par compte et ne doivent pas agir avec la session d'un autre compte ; ils peuvent reprendre si le compte d'origine se reconnecte. Cela conserve les opérations durables en attente plutôt que de les effacer silencieusement.

### 4. Données locales conservées entre comptes

- Les profils de jeu et leurs files de captures sont conservés localement après déconnexion, conformément au message affiché dans l'interface. Les files de captures sont indexées par identifiant de profil et les données de propriété des profils sont gérées séparément.
- La boîte de réception des captures partagées et les caches de codes cadeaux sont des données locales applicatives ; aucun jeton de session n'y est stocké dans les chemins examinés.
- Les états de notification des propositions sont mémorisés dans les préférences `lands_of_jail_account_v1`, avec des clés par identifiant de proposition. Ils ne sont pas purgés au sign-out. Cela peut conserver un historique d'état entre sessions sur le même appareil ; l'impact est limité à des métadonnées de statut, mais une séparation explicite par compte serait plus nette.

### 5. Défaut confirmé — photo de proposition en attente non liée au propriétaire

Dans `ImprovementRequestsScreen.kt` :
- la photo à réessayer est écrite dans `filesDir/pending_idea_photo_<requestId>.bin` ;
- les préférences `lands_of_jail_account_v1` conservent uniquement `pending_idea_photo_request_id` et `pending_idea_photo_mime` ;
- au chargement de l'écran, la photo est relue depuis le fichier à partir de cet identifiant ;
- le code ne mémorise pas le `user_id` qui a créé la demande et ne compare pas le propriétaire de la demande à la session courante avant de restaurer la photo.

Conséquence : après déconnexion puis connexion d'un autre compte sur le même appareil, la nouvelle session peut recharger en mémoire une photo déposée par le compte précédent et tenter de la rattacher à son ancienne demande. Le serveur doit refuser l'opération si le compte n'est pas propriétaire, mais la conservation locale et la tentative inter-comptes sont indésirables.

Correction recommandée pour un lot ultérieur :
1. enregistrer le propriétaire UUID avec l'identifiant et le MIME ;
2. ne restaurer ni afficher ni envoyer la photo si le propriétaire ne correspond pas à la session courante ;
3. purger de manière atomique les métadonnées et le fichier lors d'un changement de compte, avec une politique explicite pour les transferts déjà en cours ;
4. ajouter des tests de reprise avec même compte, compte différent, session absente et fichier orphelin.

Le correctif n'est pas appliqué dans ce groupe afin de ne pas modifier le comportement de reprise sans traiter aussi les états d'upload et les changements de session concurrents.

## Conclusion

- Pas de permission Android manifest manifestement excessive dans le périmètre inspecté.
- Sauvegarde Android classique désactivée ; transfert constructeur/appareil-à-appareil à confirmer sur matériel.
- Session Supabase chiffrée et suppression locale durable à la déconnexion.
- Les données de jeu locales sont volontairement conservées après déconnexion ; les workers cloud sont épinglés à leur compte.
- Un défaut concret de séparation inter-comptes reste à corriger pour la photo de proposition en attente.
- Les métadonnées de statut des propositions restent également globales à l'installation et méritent une séparation par compte.

## Hors périmètre / validation ultérieure

Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été exécuté, conformément à la consigne d'attendre la fin de tous les lots. Aucun changement Supabase, stockage distant ou donnée de production n'a été effectué. La validation des transferts Android et des notifications sur appareils réels reste à effectuer pendant la campagne finale.
