# Groupe 2653–2672 — Quarantaine des captures

## Périmètre
Durcissement de la conservation des valeurs d'inbox corrompues dans le journal de quarantaine.

## Défaut corrigé
La fonction `CaptureInboxQuarantine.preserveAndRemove` acceptait des clés source et journal identiques. Dans ce cas, l'éditeur SharedPreferences pouvait écrire le journal puis supprimer la même clé, ou remplacer le journal par la valeur de remplacement. Cela risquait de perdre la copie de récupération.

## Changements
- Refus des clés source ou journal vides/blanches.
- Refus explicite lorsque les deux clés sont identiques, avant toute lecture ou écriture.
- Tests de non-régression vérifiant que la valeur d'origine reste intacte et qu'aucun journal n'est créé dans ces cas.
- Aucun changement au format du journal, à la migration historique ou au traitement des captures valides.

## Fichiers
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureInboxQuarantine.kt`
- `android/app/src/test/java/com/landsofjail/assistant/capture/CaptureInboxQuarantineTest.kt`

## Vérification
Tests ajoutés, non exécutés conformément à la consigne de différer la validation globale. Aucun build, lint, workflow Actions ou APK lancé. Aucune donnée utilisateur, capture existante ou donnée Supabase modifiée.

## Suivi
Groupe de suivi 2653–2672. Les 20 lots constituent le périmètre de suivi du groupe, pas 20 fonctionnalités indépendantes.
