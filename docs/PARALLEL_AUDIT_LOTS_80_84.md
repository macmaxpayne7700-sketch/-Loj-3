# Lots 80–84 — contrôles Android et continuité des captures

Branche : `android/rebuild-from-main`.
Aucun build, test, workflow Actions ou APK lancé.

## Lot 80 — Usage Access pendant le fonctionnement
- **FAIT / CODE EXISTANT** : permission contrôlée au démarrage et à chaque cycle de surveillance ; l'accès révoqué déclenche arrêt, remise à zéro du reducer, suppression de la notification et arrêt du service.
- **FAIT / CODE EXISTANT** : `SecurityException` entre le précontrôle et `queryEvents()` est traité comme révocation, pas comme une absence d'événement.
- **À FAIRE** : test instrumenté réel de révocation depuis les Paramètres pendant que le service tourne, puis réactivation et redémarrage volontaire. Le test unitaire du reducer ne couvre pas AppOps/UsageStatsManager.

## Lot 81 — Déclaration des services au premier plan
- **AUDITÉ — CONFORME STATIQUEMENT** : manifeste déclare `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`; service déclare `specialUse|mediaProjection` et propriété `PROPERTY_SPECIAL_USE_FGS_SUBTYPE`.
- **FAIT / CODE EXISTANT** : démarrage surveillance passe explicitement `FOREGROUND_SERVICE_TYPE_SPECIAL_USE` ; capture ponctuelle promeut le service en `FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`.
- **À FAIRE** : validation sur Android 14/15/16 réels, particulièrement démarrage depuis notification, refus permission, retour arrière de la boîte de consentement et projection révoquée. L'audit statique ne remplace pas un essai appareil.

## Lot 82 — Cycle de vie MediaProjection
- **FAIT / CODE EXISTANT** : callback `MediaProjection.Callback.onStop` enregistré avant création du VirtualDisplay ; délai de sécurité, fermeture ImageReader/VirtualDisplay, arrêt projection et reprise/arrêt du mode surveillance.
- **FAIT / CODE EXISTANT** : la capture est déclenchée uniquement après le résultat de consentement système demandé depuis l'action explicite « Analyser l'écran ».
- **À FAIRE** : essais appareils sur arrêt via privacy chip, rotation/changement d'affichage, écran verrouillé, activité tuée et double appui. Pas de test automatisé de MediaProjection réelle identifié dans les tests lus.

## Lot 83 — Persistance de capture en cas d'échec
- **FAIT / CODE EXISTANT** : JPEG écrit d'abord dans fichier temporaire, fsync, contrôle taille, renommage atomique ; source supprimée seulement après staging durable dans la file d'analyse.
- **FAIT / CODE EXISTANT** : échec avant commit de l'inbox supprime uniquement la source temporaire non possédée ; après commit, source conservée pour reprise.
- **À FAIRE** : scénario instrumenté kill process entre écriture JPEG, commit de l'inbox, copie vers `analysis-captures` et suppression de la source.

## Lot 84 — nettoyage et reprise
- **FAIT / CODE EXISTANT** : suppression limitée au dossier privé `filesDir/captures`, aux fichiers locaux attendus ; les URI externes/non-file sont refusées. Tests unitaires de propriété et d'erreurs fatales présents.
- **À FAIRE** : prouver sur appareil qu'un fichier orphelin encore référencé par la file ne peut pas être purgé au démarrage ; contrôler le comportement disque plein et renommage échoué.
- **PRÉCAUTION** : ne pas ajouter de purge globale ou de limite arbitraire aux captures tant que le registre de la file durable ne prouve pas qu'elles sont orphelines.

## Bilan
- **FAIT / CONFIRMÉ PAR LECTURE** : surveillance réagit à la révocation Usage Access ; types FGS distincts ; consentement MediaProjection explicite ; nettoyage des ressources de projection ; capture temporaire atomisée et conservation avant transfert durable.
- **AUDITÉ NON MODIFIÉ** : lots 80–84. Aucun changement de code dans cette série.
- **À FAIRE** : tests instrumentés Android et validation multi-versions réservés à la phase de tests K.
- Aucun compte, profil, capture, archive ou secret modifié/supprimé.
