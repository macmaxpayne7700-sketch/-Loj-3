# Lots 833–852 — récupération groupée et sûre des profils Cloud

Branche : `android/rebuild-from-main`
Objectif : permettre de récupérer sur un nouvel appareil les profils complets d'un compte Supabase, y compris les données du joueur et la progression du Coach, sans remplacer les profils locaux existants.

## Lots 833–840 — parcours utilisateur

- **833 — Audit du contenu cloud** : les lignes `game_account_profiles` contiennent un état JSON versionné avec `SavedPlayerProfile` et, lorsque disponible, `ProgressionPlayerProfile`.
- **834 — Données joueur** : l'état du profil sauvegarde les héros, robots, puissance, ressources, QG/Forticlad, analyses et autres données du profil.
- **835 — Progression Coach** : elle reste attachée au même identifiant de profil dans l'enveloppe versionnée.
- **836 — Compatibilité historique** : les anciennes lignes contenant uniquement le profil joueur restent lisibles ; elles ne fabriquent pas de progression absente.
- **837 — Action groupée** : ajout d'un bouton « Récupérer les profils manquants » dans la carte de sauvegarde Cloud.
- **838 — Prévisualisation** : le nombre de profils valides à ajouter et le nombre de lignes ignorées sont indiqués avant confirmation.
- **839 — Confirmation explicite** : l'utilisateur confirme avant toute écriture locale.
- **840 — Restauration individuelle conservée** : le bouton de restauration par profil reste disponible.

## Lots 841–848 — protections et stockage

- **841 — Ajout seulement** : tout identifiant déjà présent localement est ignoré ; aucune fusion ni substitution silencieuse.
- **842 — Contrôle du propriétaire** : les lignes d'un autre compte sont ignorées et chaque profil accepté reçoit un marqueur de propriété du compte authentifié.
- **843 — Session verrouillée** : l'identité de session est revérifiée sous le verrou de session avant écriture.
- **844 — Verrou de stockage** : le plan, la lecture locale et l'écriture se déroulent sous le verrou exclusif de sauvegarde.
- **845 — Autosauvegardes en attente invalidées** : les écritures anciennes ne peuvent pas repasser après la récupération.
- **846 — Écriture atomique** : profils, marqueurs de propriété et progression Coach sont enregistrés dans une seule transaction SharedPreferences ; un échec de commit est signalé.
- **847 — Données Coach** : chaque progression est réassociée à son profil et enregistrée avec sa clé propre ; aucune progression d'un autre profil n'est réutilisée.
- **848 — Images locales protégées** : les URI d'images provenant du JSON cloud sont effacées ; aucune URI distante n'est considérée comme un fichier local valide.

## Lots 849–852 — validation et limites

- **849 — Cohérence du nom** : le nom de profil du JSON doit correspondre au nom affiché par la ligne Cloud.
- **850 — Limites et doublons** : contrôle de la taille et de la validité des données, des doublons et de la limite de 100 profils ; les entrées invalides sont ignorées.
- **851 — Tests unitaires ajoutés** : couverture de l'ajout sans écrasement, des comptes étrangers, des doublons, des identifiants incohérents, de la progression Coach et du nom divergent.
- **852 — Contrôle statique seulement** : les signatures du parcours Paramètres → carte Cloud → récupération groupée ont été vérifiées. Les tests ne sont pas exécutés.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/ui/CloudPlayerProfileBackupCard.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/SettingsScreen.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/LandsOfJailApp.kt`
- `android/app/src/main/java/com/landsofjail/assistant/data/CloudGameAccountProfilePayload.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudGameAccountProfileRestorePlanTest.kt`

## Statut honnête

- **Code modifié** : oui. Parcours de récupération groupée ajouté, avec confirmation et protections de propriété.
- **Récupération des données** : les profils joueurs complets et la progression Coach sont restaurés ensemble lorsque présents dans la sauvegarde Cloud.
- **Profils locaux existants** : conservés, non fusionnés et non remplacés par la récupération groupée.
- **Images de captures** : non restaurées par les profils Cloud ; les URI locales ne sont pas inventées.
- **Tests unitaires** : ajoutés, mais non exécutés.
- **Build/Lint/APK/appareil** : non exécutés conformément à la consigne de terminer les chantiers avant la validation finale.
- **Supabase distant** : aucune modification de schéma, RPC, RLS ou données.
- **main** : inchangée.

À valider ensuite : nouvel appareil vide, appareil contenant déjà des profils, compte différent, progression Coach présente/absente, stockage saturé, interruption pendant commit et compte changé pendant la confirmation.
