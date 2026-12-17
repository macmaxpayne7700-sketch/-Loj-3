# Audit parallèle — lots 4253–4272

## Périmètre
Interface du Coach IA : saisie et affichage des objectifs, persistance des niveaux, historique des observations, changement de profil et comportement après échec d'enregistrement.

## Défauts corrigés

### 1. Le niveau saisi pouvait rester masqué par une observation antérieure
Le formulaire enregistrait le niveau confirmé dans la liste historique `levels`, mais n'ajoutait pas l'observation correspondante à `calculatorObservations`. Dès que cet historique provenance-aware était déjà présent, `confirmedLevel()` le consultait en priorité et pouvait continuer à afficher l'ancienne valeur.

Correction :
- ajout de `recordManualLevelValue` dans `ProgressionPlayerProfile`;
- enregistrement cohérent dans la liste legacy et dans l'historique des observations;
- observation canonique `progression:level:<id>`, source `MANUAL_CONFIRMATION`, horodatage fourni et priorité manuelle;
- conservation des anciennes observations pour préserver la provenance et l'historique;
- formulaire connecté à cette méthode.

Test ajouté : `manualLevelEntryUpdatesCalculatorHistoryWithoutDiscardingOlderObservations`. Il vérifie qu'une valeur manuelle récente devient la valeur confirmée, que l'ancienne observation reste conservée et que les deux représentations sont synchronisées.

### 2. Le formulaire effaçait les niveaux même si l'enregistrement échouait
La fonction de persistance affichait un message d'échec mais ne renvoyait aucun résultat; le formulaire vidait ensuite les champs dans tous les cas. Une panne de stockage pouvait donc faire perdre la saisie non enregistrée.

Correction :
- `persistProfileChange` renvoie maintenant un booléen;
- les champs de niveau ne sont réinitialisés qu'après un enregistrement réussi;
- en cas d'échec, les valeurs saisies restent présentes et le message localisé est conservé.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/model/ProgressionPlayerProfile.kt`
- `android/app/src/main/java/com/landsofjail/assistant/ui/ProgressionCoachScreen.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/ProgressionPlayerProfileTest.kt`

## Vérifications et limites
- Correctifs enregistrés sur `android/rebuild-from-main`.
- Aucun test exécuté; le nouveau test est écrit mais reste à exécuter pendant la campagne finale.
- Aucun lint, compilation, build, APK ou workflow GitHub Actions lancé.
- Aucune opération Supabase ni suppression de données.
- Le chargement de profil reste lié à `profileId` et à son effet Compose; le chargement réinitialise l'état `profileLoaded` avant de remplacer le profil affiché.

## Conclusion
Deux défauts concrets de cohérence UI/persistance ont été corrigés. Les champs saisis sont désormais conservés en cas d'échec et le niveau manuel enregistré alimente bien le résolveur de progression.
