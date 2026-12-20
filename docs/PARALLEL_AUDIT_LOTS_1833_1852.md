# Groupe 1833–1852 — intégrité de restauration cloud et OCR robot multilingue

Branche : `android/rebuild-from-main`  
Lots : **1833 à 1852**  
Statut : **deux correctifs ciblés ajoutés**.

## 1. Restauration cloud : doublons ambigus rejetés

Un défaut a été identifié dans `planCloudProfileRestore()` : lorsque plusieurs lignes cloud portaient le même identifiant de profil, la première ligne était acceptée et les suivantes ignorées. L'ordre des lignes du serveur ne constitue pas une règle de résolution de conflit ; la restauration pouvait donc choisir arbitrairement une version.

Correctif :
- Comptage préalable des identifiants de profil présents plusieurs fois dans la réponse cloud.
- Toutes les lignes portant un identifiant dupliqué sont désormais écartées.
- Les autres profils valides continuent d'être restaurés en mode ajout uniquement.
- Les profils locaux existants ne sont toujours jamais écrasés automatiquement.

Test actualisé : deux lignes dupliquées et une ligne incohérente doivent toutes être rejetées ; aucune version arbitraire ne doit être importée.

Fichiers :
- `CloudGameAccountProfilePayload.kt`
- `CloudGameAccountProfileRestorePlanTest.kt`

## 2. OCR robots : libellés localisés

Le parseur local reconnaissait déjà plusieurs libellés de statistiques, mais certains libellés allemands, italiens et turcs manquaient.

Ajouts :
- Niveau : `Stufe`, `livello`, `seviye`.
- Puissance : `Kampfkraft`, `potenza`, `güç`.
- Rareté : `Seltenheit`, `rarità`, `nadirlik`.

Les garde-fous existants sont conservés : les valeurs doivent être explicitement étiquetées sur la même ligne et restent marquées incertaines jusqu'à revue manuelle.

Fichiers :
- `LandsOfJailOcrParser.kt`
- `LocalRobotOcrRegressionTest.kt`

## Validation et protection

- Tests ajoutés/actualisés, **non exécutés** conformément à la consigne de différer la validation globale.
- Aucun build, lint, APK ou GitHub Actions lancé.
- Aucune donnée cloud, Supabase, SQL, RLS, compte, profil, capture ou sauvegarde réelle modifiée.
- Aucun changement de `main`.

