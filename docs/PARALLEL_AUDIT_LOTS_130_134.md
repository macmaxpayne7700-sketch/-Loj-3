# Lots 130–134 — service Android, Usage Access et MediaProjection

Branche : `android/rebuild-from-main`. Audit statique ciblé du service de détection/capture, du réducteur UsageStats et du manifeste. Aucun test, build, workflow Actions, APK ou essai sur appareil Android 14/15/16 exécuté.

## Lot 130 — démarrage du service de détection
- **AUDITÉ / GARDE-FOU PRÉSENT** : le service vérifie Usage Access avant de démarrer la surveillance ; sans autorisation, il réinitialise l'état, retire les notifications/barres et s'arrête.
- **AUDITÉ / GARDE-FOU PRÉSENT** : le contrôle est répété pendant la boucle ; une révocation ou une `SecurityException` arrête la surveillance au lieu de traiter l'erreur comme une absence d'événement.
- **À FAIRE** : test AppOps de révocation entre deux cycles et entre précontrôle et `queryEvents`, plus vérification réelle du comportement constructeur OEM.
- **NON MODIFIÉ** : aucune permission ni préférence.

## Lot 131 — transitions UsageStats et ambiguïtés temporelles
- **AUDITÉ / GARDE-FOU PRÉSENT** : lecture incrémentale avec chevauchement de 2 secondes, fenêtre initiale bornée à 24 heures et état protégé par verrou.
- **AUDITÉ / GARDE-FOU PRÉSENT** : transitions contradictoires au même timestamp invalident temporairement le package courant au lieu de choisir selon l'ordre d'itération.
- **À FAIRE** : tests instrumentés d'événements tardifs, timestamp égal contradictoire, changement d'heure système et fenêtre de reprise après processus tué.
- **NON MODIFIÉ** : aucun historique UsageStats.

## Lot 132 — démarrage et types de services au premier plan
- **AUDITÉ / GARDE-FOU PRÉSENT** : manifeste déclare `specialUse|mediaProjection`, permissions FGS correspondantes et motif `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.
- **AUDITÉ / GARDE-FOU PRÉSENT** : la surveillance utilise le type spécial ; la capture ponctuelle promeut le service en type MediaProjection.
- **À FAIRE / BLOQUANT VALIDATION APPAREIL** : vérifier les conditions de démarrage, notifications, restrictions constructeur et conformité Android 14/15/16 sur appareil réel ; l'audit statique ne remplace pas ces essais.
- **NON MODIFIÉ** : aucun manifeste ou permission.

## Lot 133 — cycle MediaProjection
- **AUDITÉ / GARDE-FOU PRÉSENT** : capture déclenchée par consentement système ; un seul flux de capture actif ; callback MediaProjection enregistré avant la création du VirtualDisplay ; délai de sécurité et libération des ressources lors de révocation/timeout.
- **AUDITÉ / GARDE-FOU PRÉSENT** : le service relâche VirtualDisplay, ImageReader et MediaProjection lors de l'arrêt normal et dans `onDestroy`.
- **À FAIRE** : tests appareil pour refus consentement, arrêt via privacy chip, rotation/densité, application en arrière-plan, deuxième demande pendant capture et destruction processus.
- **NON MODIFIÉ** : aucune capture ou permission MediaProjection.

## Lot 134 — persistance du JPEG final
- **AUDITÉ / GARDE-FOU PRÉSENT** : écriture dans fichier temporaire privé, `fd.sync()`, contrôle de longueur, renommage avant publication de l'URI ; le JPEG final n'est pas nettoyé comme un temporaire.
- **AUDITÉ / GARDE-FOU PRÉSENT** : les anciens JPEG finaux ne sont pas supprimés au moment de la capture ; le nettoyage séparé vérifie l'inbox et la rétention.
- **À FAIRE** : tests d'arrêt brutal avant/après sync, avant/après rename et avant/après commit inbox ; vérifier les permissions et l'intégrité de l'URI à la reprise.
- **NON MODIFIÉ** : aucun fichier JPEG ou temporaire.

## Bilan des lots 130–134
- **FAIT / AUDITÉ** : contrôle Usage Access, gestion des timestamps ambigus, déclaration FGS, cycle MediaProjection et staging JPEG atomique.
- **À FAIRE / VALIDATION K** : essais Android réels API 34/35/36 et tests instrumentés des pannes énumérées.
- **NON EXÉCUTÉS** : tous les tests, compilation, lint, build, Actions et APK.
- Aucune donnée utilisateur, capture, permission, compte, session ou donnée Supabase modifié/supprimé.
