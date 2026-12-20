# Groupe 5553–5592 — service de surveillance et capture MediaProjection

## Périmètre inspecté
- `GameForegroundMonitorService.kt`
- `UsageStatsDetector.kt`
- `UsageForegroundEventState.kt`
- `AndroidManifest.xml`
- `UsageForegroundEventStateTest.kt`
- Configuration Android : compileSdk 35, targetSdk 35, minSdk 26.

## Défaut identifié et corrigé
Quand le service de surveillance était déjà actif, le démarrage d'une capture ponctuelle appelait `startForeground` avec le seul type `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`. Or la boucle de surveillance UsageStats continuait pendant la capture. Sur Android 14+ (API 34+), le type `SPECIAL_USE` était donc retiré temporairement alors que la fonction de surveillance restait active.

Correction dans `GameForegroundMonitorService.promoteAndCaptureSingleFrame` :
- API 34+ et surveillance déjà active : déclarer simultanément `MEDIA_PROJECTION | SPECIAL_USE` ;
- API 29–33 : conserver `MEDIA_PROJECTION` ;
- API 26–28 : conserver le type zéro comme auparavant.
Les deux permissions et les deux types nécessaires sont déjà déclarés au manifeste. La fin de capture rétablit le type de surveillance seul via `startAsMonitoringForeground`. Le parcours de capture ponctuelle sans surveillance préalable reste inchangé.

Commit correctif : `9d467544c32fca48b096b9b6b7ce5765b12671b7`.
Readback effectué : le bloc modifié a été relu sur la branche et correspond au correctif publié.

## Autres contrôles
- La révocation de Usage Access pendant le polling arrête la surveillance et remet l'état de détection à faux.
- Une `SecurityException` de `queryEvents` est traitée comme accès indisponible et réinitialise le curseur.
- Les fenêtres temporelles sont bornées et ordonnées ; un recul de l'horloge réinitialise l'état.
- Les événements de même timestamp contradictoires invalident l'état jusqu'à un événement strictement plus récent.
- Le manifeste déclare `specialUse` et `mediaProjection`, les permissions correspondantes et le sous-type special-use.
- Les tests existants couvrent le réducteur d'événements et les fenêtres temporelles, mais pas le calcul du masque de types FGS ni l'intégration Android du basculement surveillance/capture.

## Vérifications non exécutées
Conformément à la consigne de fin de chantier, aucun test, lint, build, compilation, APK ou GitHub Actions n'a été lancé. Le correctif reste donc à valider lors de la campagne globale finale, notamment sur Android 14/15.
Aucune modification Supabase, SQL, RLS ou production.

## Statut
- Correctif de code : publié sur `android/rebuild-from-main`.
- Tests : non exécutés, campagne globale différée.
- Branche `main` : non modifiée.
