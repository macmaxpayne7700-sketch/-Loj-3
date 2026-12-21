# Audit de couverture linguistique Android — état vérifié

Date de vérification : 19/12/2026  
Branche : `android/rebuild-from-main`  
Périmètre : Android natif uniquement.

## État de l'enum de langue sur la branche cible

Le fichier `android/app/src/main/java/com/landsofjail/assistant/model/GameModels.kt` expose actuellement sept langues sélectionnables via `AppLanguage.entries` :

- Français (`fr`)
- Turc (`tr`)
- Russe (`ru`)
- Chinois (`zh-CN`)
- Allemand (`de`)
- Anglais (`en`)
- Italien (`it`)

L'italien est donc bien présent dans l'enum cible. Le présent audit remplace l'affirmation précédente de six langues, devenue obsolète.

## Japonais et coréen

- Les codes JA et KO ne sont pas présents dans l'enum de la branche cible.
- La fonction de libellés de secours FCM reconnaît déjà `ja` et `ko`, mais cela ne prouve pas une couverture complète de l'application.
- La branche historique `audit/ameliorations-android` contient une version de `GameModels.kt` avec neuf entrées (FR/EN/DE/TR/RU/ZH/IT/JA/KO) et des références JA/KO dans `LandsOfJailApp.kt`.
- Cette branche historique est divergente de la cible : son code ne doit pas être copié en bloc. Les écrans, modèles, aides, messages, erreurs, notifications et ressources doivent être comparés et portés sélectivement.

## Authentification et première ouverture

La branche cible possède `SupabaseAccountCard.kt`, appelé depuis `SettingsScreen.kt`. La carte comprend inscription/connexion, session, déconnexion et champs de profil/alliance à la création du compte.

Correction apportée le 22/12/2026 : `LandsOfJailApp.kt` impose maintenant une session Supabase valide et vérifiée avant de monter l'interface authentifiée. Sans session, seule la carte inscription/connexion est affichée ; après déconnexion, expiration ou invalidation de session, l'accès à toutes les fonctions est fermé. Le mode découverte de deux minutes a été retiré du code actif. La langue de la porte d'entrée est actuellement déterminée depuis la langue de l'appareil ; le choix explicite de langue avant inscription reste à traiter dans le parcours de première ouverture.

## Notifications

`FcmMessagingService.kt` contient des libellés de secours localisés pour FR (fallback), EN, DE, TR, RU, ZH et IT, ainsi que JA et KO. La couverture des notifications réellement envoyées par le serveur et des autres messages système reste à auditer séparément.

## Contrôles encore requis avant d'activer neuf langues

1. Inventorier les `when(AppLanguage)`, fonctions de traduction et textes codés en dur dans tous les écrans Android.
2. Comparer les traductions cible avec la branche historique à neuf langues, sans fusion globale.
3. Compléter les chaînes JA/KO dans les écrans, aides ⓘ, Coach, erreurs, compte, alliance et notifications.
4. Vérifier la langue des contenus OCR/serveur indépendamment de la langue d'interface.
5. Ajouter des tests de couverture et de non-régression pour chaque écran et message critique.
6. Préserver les préférences linguistiques des profils existants et un fallback sûr.

## Complément — paramètres et repli italien (22/12/2026)

L'audit du helper de traduction de `SettingsScreen.kt` a révélé qu'un argument italien facultatif (`it = en`) permettait à une chaîne oubliée de retomber silencieusement en anglais. La dernière chaîne concernée, dans l'aide de détection en arrière-plan, a reçu sa traduction italienne. L'argument italien est maintenant obligatoire pour chaque appel à ce helper : une traduction manquante provoquera une erreur de compilation plutôt qu'un repli silencieux. Le contrôle statique des appels a trouvé et corrigé une seule occurrence incomplète. Compilation non exécutée.

## Statut vérifié

- Enum cible : **7 langues présentes**.
- Italien : **présent et sélectionnable par l'enum** ; couverture complète de chaque écran non certifiée par cet audit.
- Japonais / coréen : **absents de l'enum cible** ; présence partielle dans FCM et dans une branche historique divergente.
- Carte de compte dans les paramètres : **présente**.
- Connexion/inscription imposée avant toute fonction : **implémentée dans la porte d'entrée racine ; tests ajoutés mais non exécutés**.
- Tests, lint, build et APK dans ce sous-lot : **non exécutés**.
