# Audit parallèle 6673–6712 — cycle de vie du service de détection et MediaProjection

Date : 2026-12-17  
Dépôt : `macmaxpayne7700-sketch/-Loj-3`  
Branche : `android/rebuild-from-main`

## Périmètre inspecté

- `android/app/src/main/java/com/landsofjail/assistant/service/GameForegroundMonitorService.kt`
- `android/app/src/main/java/com/landsofjail/assistant/service/UsageStatsDetector.kt`
- `android/app/src/main/java/com/landsofjail/assistant/service/UsageForegroundEventState.kt`
- `android/app/src/main/java/com/landsofjail/assistant/capture/ScreenCaptureConsentActivity.kt`
- `android/app/src/main/java/com/landsofjail/assistant/MainActivity.kt`
- `android/app/src/main/AndroidManifest.xml`

## Défaut confirmé et corrigé

### État de détection périmé après destruction du service

Les états `_isRunning` et `_detectedGameForeground` sont des `MutableStateFlow` statiques dans le processus. Le chemin normal d'arrêt remet les deux à faux. En revanche, `onDestroy()` ne remettait à faux que `_isRunning`.

Si Android détruisait le service alors que le jeu était considéré au premier plan, l'état partagé `detectedGameForeground` pouvait rester vrai dans le processus jusqu'à une remise à zéro ultérieure. Les observateurs UI pouvaient donc afficher une détection périmée.

Correction appliquée : remise à faux de `_detectedGameForeground` dans `onDestroy()`, à côté de `_isRunning`. Changement limité au cycle de vie existant, sans modifier la logique de détection ni le comportement de capture.

## Contrôles complémentaires

- Le service est déclaré non exporté ; ses actions de démarrage et d'arrêt passent par des intents explicites.
- Le démarrage de la surveillance recontrôle l'autorisation Usage Access et arrête le service si elle est absente.
- Le détecteur traite la révocation entre contrôle AppOps et interrogation UsageStats, et réinitialise son curseur en cas d'échec de sécurité.
- La capture MediaProjection est déclenchée après consentement système explicite ; le service gère le rappel `onStop`, le délai de capture et la libération de l'écran virtuel, du lecteur et de la projection.
- Les dimensions et le tampon de capture sont bornés avant allocation bitmap.
- Le JPEG est écrit dans un fichier temporaire, synchronisé, puis renommé avant publication dans la file persistante.

Aucun autre défaut suffisamment démontré dans ce périmètre n'a été corrigé.

## Vérification et limites

- Modification de code effectuée ; aucune migration Supabase ni écriture de données de production.
- Aucun test, lint, build, compilation APK ou workflow GitHub Actions exécuté, conformément à la consigne de différer la validation globale jusqu'à la fin des lots.
- Le correctif devra être couvert par un test de cycle de vie / état du service lors de la campagne finale sur appareil et en tests automatisés.

