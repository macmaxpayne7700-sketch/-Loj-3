# Groupe 5713–5752 — audit du cycle de vie de l’autorisation MediaProjection

## Périmètre inspecté
- `capture/ScreenCaptureConsentActivity.kt`
- `capture/CaptureTempFileCleanup.kt`
- `capture/CaptureInboxQuarantine.kt`
- `MainActivity.kt` (parcours de capture et boîte de réception)
- `service/GameForegroundMonitorService.kt`
- `AndroidManifest.xml`
- Tests existants de `CaptureTempFileCleanup` et `CaptureInboxQuarantine`

## Défaut confirmé
`ScreenCaptureConsentActivity.onCreate()` relançait systématiquement le dialogue système MediaProjection, même lorsque l’activité était recréée avec un état sauvegardé. Le registre Activity Result restaure déjà les résultats en vol : une nouvelle demande depuis `onCreate` pouvait donc dupliquer le parcours d’autorisation.

En outre, `requestedProfileId` était relu depuis les préférences à chaque recréation. Si le profil actif changeait pendant que l’autorisation système était affichée, le résultat restauré pouvait être associé au nouveau profil plutôt qu’au profil choisi lors du lancement initial.

## Correctif appliqué
Commit code : `f6ff5cbc723f8b05f1eef3af9f78c1325c7e1d01`

Dans `ScreenCaptureConsentActivity.kt` :
- sauvegarde de l’identifiant du profil dans `onSaveInstanceState` ;
- restauration prioritaire de cet identifiant dans `onCreate` ;
- lancement de la demande MediaProjection uniquement lorsque `savedInstanceState == null` ;
- conservation du callback existant et du transfert vers `GameForegroundMonitorService.runSingleCapture`.

Le changement est limité au cycle de vie de l’activité d’autorisation ; il ne modifie ni le service de capture, ni la persistance des images, ni les permissions du manifeste.

## Contrôle après écriture
Readback GitHub effectué sur la branche `android/rebuild-from-main`. Le blob relu est `47b184425b26e42c4ebd342b3bfd62de96e44fce`. Les trois vérifications attendues sont présentes : sauvegarde du profil, restauration du profil et garde empêchant le second lancement.

Les tests existants de nettoyage temporaire et de quarantaine ont été consultés. Aucun test automatisé spécifique à la recréation de cette activité n’a été trouvé dans les chemins examinés. Aucun test n’a été exécuté.

## Limites et statut
- Audit statique ciblé uniquement ; comportement système à confirmer lors de la campagne finale sur appareil.
- Aucun test, lint, compilation, build, APK ou GitHub Actions lancé, conformément à la consigne d’attendre la fin de tous les lots.
- Aucun changement Supabase, SQL, RLS ou production.
- Dépôt modifié : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main` uniquement.
- Dépôt GitHub 1 `Macfly125/Land-of-jail-assistante-` non modifié.
