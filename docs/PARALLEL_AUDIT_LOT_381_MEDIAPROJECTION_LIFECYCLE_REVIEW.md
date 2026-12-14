# Lot 381 — audit complémentaire du cycle MediaProjection

## Périmètre contrôlé
- Déclaration du service et permissions FGS dans `AndroidManifest.xml`.
- Démarrage / arrêt du service et transitions surveillance ↔ capture ponctuelle.
- Consentement système dans `ScreenCaptureConsentActivity`.
- Callback de révocation MediaProjection, délai maximal, création ImageReader / VirtualDisplay.
- Fermeture des images, recyclage des bitmaps, publication durable dans la file de captures.
- Conservation du profil actif demandé au moment où l'écran de consentement est lancé.

## Résultat
Après la correction du Lot 380, aucun autre défaut certain n'a été établi dans ce périmètre lors de cette revue statique. Le consentement annulé ne lance pas de capture ; le profil est figé avant l'ouverture de la boîte système ; la projection est arrêtée dans les chemins de fin/revocation ; les ressources Image et Bitmap sont libérées dans les blocs de nettoyage ; la capture n'est publiée qu'après écriture locale et commit de la file.

Ce résultat est un audit de code, pas une validation sur appareil. Les comportements réels Android 14/15/16 et les scénarios de révocation restent à vérifier pendant le lot K.

## Garde-fous
- Aucun test, lint, build Gradle, workflow Actions ou APK lancé.
- Aucun changement Supabase.
- Branche `main` laissée intacte.
