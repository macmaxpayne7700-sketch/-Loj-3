# Groupe 7833–7912 — audit final des paramètres, du compte et de l'espace Alliance

## Périmètre inspecté
- `SettingsScreen.kt` : sélection de langue, accès au compte, sauvegardes et ouverture de la boutique externe.
- `SupabaseAccountCard.kt` : inscription/connexion, confirmation e-mail, création ou demande d'adhésion à une alliance, rafraîchissement de session et déconnexion.
- `AllianceScreenRestored.kt` : chargements cloud, contrôles d'identité après suspension, permissions UI, opérations de gestion et états locaux.
- `MainActivity.kt` : démarrage, reprise au premier plan, synchronisation FCM, partage entrant et traitement des intents.

## Résultat
Aucun nouveau défaut bloquant suffisamment démontré pour justifier un patch dans ce dernier groupe d'audit.

## Contrôles positifs
- Le sélecteur de langue utilise les entrées de `AppLanguage` et les libellés de paramètres couvrent les sept langues Android.
- L'inscription différée sans session ne déclenche pas la liaison du profil invité ; cette liaison n'est proposée qu'après obtention d'une session authentifiée.
- La création d'un espace d'alliance R5 et la demande d'adhésion pour un rang inférieur suivent deux parcours distincts.
- Les actions cloud de l'espace Alliance capturent l'identité utilisateur et l'identifiant d'alliance, puis revérifient ces valeurs après les appels suspendus avant de publier les résultats.
- Les chargements déclenchés par changement d'alliance sont liés à `LaunchedEffect(linkedAllianceId, cloudUserId)` et vérifient l'annulation entre les appels.
- L'activité réenfile la synchronisation du profil au retour au premier plan et restaure la boîte de réception des partages sous le coordinateur exclusif.
- L'ouverture de GamerMall gère maintenant explicitement l'absence d'application capable de traiter l'intent.

## Points de vigilance pour la campagne de tests
- Parcours complet inscription avec confirmation e-mail différée, puis connexion ultérieure et rattachement de l'alliance.
- Changement de compte/alliance pendant chacune des opérations cloud sensibles, y compris suppression d'annonce et vérification de profil.
- Déconnexion hors réseau et réconciliation du token FCM à la reconnexion.
- Partages ACTION_SEND et ACTION_SEND_MULTIPLE, autorisations URI persistables ou temporaires, et arrêt du processus pendant l'import.
- Retour au premier plan pendant la synchronisation cloud automatique et après restauration ZIP.

## Clôture de la phase d'audit
- Rapport d'audit uniquement ; aucun changement de code dans ce groupe.
- Les lots planifiés jusqu'à 7912 sont maintenant documentés.
- Les tests automatisés, lint, compilation, build Android, APK et workflows Actions restent volontairement non exécutés ; ils constituent la prochaine phase.
- Aucun changement Supabase ou production.
- Dépôt : `macmaxpayne7700-sketch/-Loj-3`, branche `android/rebuild-from-main`.
- GitHub 1 non modifié.
