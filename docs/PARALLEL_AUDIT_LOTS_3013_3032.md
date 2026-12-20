# Groupe de lots 3013–3032 — Synchronisation cloud automatique

## Périmètre

Ce groupe de suivi traite la classification des erreurs rencontrées par le Worker de synchronisation automatique des profils secondaires.

## Correction réalisée

Fichier : `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorker.kt`

- La classification examine jusqu'à huit niveaux de causes afin de reconnaître les erreurs réseau encapsulées.
- Les conflits de révision et les changements de compte restent terminaux, même si une exception intermédiaire est une `IOException`.
- Les exceptions réseau connues (timeout socket, DNS/hôte introuvable, connexion refusée et socket) et les messages de réseau temporaire/HTTP 5xx restent réessayables.
- Une `IOException` générique ne suffit plus à déclencher une nouvelle tentative : une erreur locale permanente ne doit pas créer une boucle WorkManager.

## Régression couverte

Fichier : `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileAutoSyncWorkerWiringTest.kt`

Ajouts :
- exception réseau encapsulée considérée comme temporaire ;
- erreur locale d'accès au fichier considérée comme permanente ;
- conflit encapsulé toujours non réessayable.

Les tests ont été ajoutés mais **n'ont pas été exécutés**.

## Sécurité et données

- Aucun changement au protocole réseau, au compare-and-swap Supabase ou à la propriété des profils.
- Aucune donnée utilisateur, capture, profil, compte, session ou donnée Supabase n'a été modifiée.
- Aucun secret ou jeton n'a été ajouté aux données WorkManager.

## Vérifications différées

Conformément à la consigne du projet, aucun test global, build, compilation, lint, workflow GitHub Actions ou APK n'a été lancé. La validation ciblée sera effectuée avec la campagne finale.

## Comptabilisation

Le groupe 3013–3032 est un lot de suivi de 20 unités. La correction concrète ci-dessus est l'élément de code livré dans ce groupe ; les numéros de lots ne représentent pas 20 fonctionnalités indépendantes.
