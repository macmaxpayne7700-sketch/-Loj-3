# Audit parallèle — lots 1013 à 1032

Date : 2026-12-15  
Branche : `android/rebuild-from-main`  
Base contrôlée : `e6d0e18a81f994dcfff6b922797a95bce97db6ef`

## Résultat

Cette série est un audit de sûreté ciblé sur la reprise de synchronisation cloud. Aucun Worker ni file persistante n'est ajouté dans cette série : les points d'entrée et les garanties nécessaires doivent être réunis avant d'activer une tâche de fond, afin de ne pas créer une synchronisation concurrente ou rattachée au mauvais compte.

## 20 vérifications consignées

| Lot | Contrôle | Constat |
|---:|---|---|
| 1013 | Déclencheur autosync | Dans `LandsOfJailApp.kt`, la synchronisation part après la sauvegarde locale. |
| 1014 | Temporisation | Délai de 900 ms ; ce délai n'est pas une file durable. |
| 1015 | Cycle de vie | Le déclenchement est lié à la composition active ; aucune garantie de reprise après fermeture. |
| 1016 | Authentification | L'UUID de session est capturé puis revérifié avant l'envoi. |
| 1017 | Propriété | `ProfileOwnershipStore.canSync` bloque les profils non explicitement liés au compte. |
| 1018 | Profil local | L'instantané est préparé après la sauvegarde locale durable. |
| 1019 | Images | Les URI locales d'images de capture sont retirées du payload cloud. |
| 1020 | Progression Coach | La progression est relue séparément via `ProgressionProfileMigration.loadForBackup`. |
| 1021 | Cohérence | L'identifiant de progression doit correspondre à celui du profil. |
| 1022 | Validation profil | Le validateur cloud est appelé avant sérialisation/envoi. |
| 1023 | Validation progression | Le validateur Coach est appelé avant envoi. |
| 1024 | Taille | Le JSON est limité à 750 000 octets. |
| 1025 | Sérialisation | Le payload est encodé en JSON avant l'appel réseau. |
| 1026 | Conflits | `syncGameAccountProfile` utilise le contrôle CAS déjà introduit ; un conflit ne doit pas être écrasé silencieusement. |
| 1027 | Erreurs | L'échec est affiché comme synchronisation à vérifier ; il n'est pas conservé dans une file durable. |
| 1028 | Sauvegarde manuelle | La carte cloud sait envoyer un lot de profils et compter les profils envoyés. |
| 1029 | Vérification serveur | Après le lot manuel, la liste cloud est relue ; l'UI distingue l'envoi de l'actualisation de la liste. |
| 1030 | WorkManager | Aucune dépendance WorkManager n'est présente dans `android/app/build.gradle.kts`. |
| 1031 | État persistant | Aucun registre durable de statut par profil (en attente/en cours/synchronisé/conflit/échec) n'est raccordé à l'autosync. |
| 1032 | Sécurité d'une future tâche | Un Worker devra relire session, propriété, profil et progression au moment de l'exécution ; il ne devra jamais stocker de jeton dans ses données d'entrée. |

## Décision technique

Ne pas ajouter une tâche de fond qui réutiliserait un instantané périmé ou une identité de compte mise en cache. La prochaine implémentation doit :

1. enregistrer durablement une demande par identifiant de profil après le commit local ;
2. dédupliquer les demandes par profil et remplacer l'instantané en attente par la version locale la plus récente ;
3. au réveil, relire la session Supabase, vérifier l'UUID et la propriété du profil ;
4. reconstruire le payload depuis les données locales actuelles, y compris la progression Coach ;
5. appliquer validation, limite de taille et CAS existants ;
6. conserver un état explicite et un message de conflit sans écraser les données distantes ;
7. reprendre avec contrainte réseau et backoff, sans jeton ni secret dans WorkManager ;
8. annuler/neutraliser les travaux d'un ancien compte lors d'une déconnexion ou d'un changement de compte.

## Hors périmètre / non vérifié

- Aucun code d'exécution n'a été modifié dans cette série.
- Aucun test, build, Lint, workflow Actions ou APK n'a été lancé.
- Aucune donnée, table, politique RLS ou fonction Supabase n'a été modifiée.
- Aucun test sur appareil réel n'a été effectué.
- `main` reste inchangée.

## Prochaine série

Lots 1033–1052 : préparer l'état durable de synchronisation et son affichage, puis intégrer une file de fond seulement si les contrôles de session/propriété/CAS peuvent être garantis de bout en bout.
