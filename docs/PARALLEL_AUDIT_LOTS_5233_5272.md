# Groupe 5233–5272 — audit des déclencheurs WorkManager de synchronisation cloud

## Fichiers inspectés
- `MainActivity.kt`
- `LandsOfJailApp.kt`
- `CloudProfileAutoSyncWorker.kt`
- `SupabaseAuthRepository.kt`
- `ProfileOwnershipAdoption.kt`
- `CloudPlayerProfileBackupCard.kt`
- `CloudProfileAutoSyncWorkerWiringTest.kt`
- `CloudProfileAutoSyncWorkerPolicyTest.kt`

## Déclencheurs recensés
1. Autosave du profil : commit local, statut QUEUED durable, debounce 900 ms, puis enqueue. Ce chemin a besoin de préserver une exécution de suivi si une nouvelle modification arrive pendant un worker déjà actif.
2. Retour au premier plan : `MainActivity.onResume()` enqueue systématiquement le worker dès qu'une session valide existe, sans vérifier si un profil est en attente ou si une chaîne de travail est déjà planifiée.
3. Authentification réussie : le dépôt d'authentification enqueue également après sauvegarde de la session.
4. Adoption explicite : enqueue après le commit durable du rattachement du profil au compte.
5. Récupération UI : le composant de sauvegarde ré-enqueue après avoir réparé un marqueur QUEUED/SYNCING vieux de plus de 15 minutes.

## Défaut confirmé — les motifs de déclenchement ont la même politique
Tous ces chemins appellent la même méthode `enqueue`, laquelle utilise `ExistingWorkPolicy.APPEND_OR_REPLACE`.

Le déclencheur autosave/adoption a une raison valable de demander un passage supplémentaire : le worker déjà actif peut avoir construit sa liste avant la dernière sauvegarde locale ou avant l'adoption.

En revanche, `onResume()` et l'authentification ne signalent pas nécessairement une nouvelle donnée. Chaque retour au premier plan peut donc ajouter un travail à la chaîne unique du compte, même lorsque le précédent est déjà en attente ou en cours. Plusieurs retours rapprochés peuvent produire une file de passages redondants. Chaque passage reconstruit les profils autorisés et peut refaire des appels CAS même si les données n'ont pas changé ; cela augmente le trafic et peut provoquer des conflits de révision inutiles si un autre appareil a modifié le profil.

Le polling de l'écran n'enqueue pas toutes les deux secondes : il ne le fait que lorsqu'il a effectivement réparé un marqueur considéré comme abandonné après 15 minutes. Ce chemin est donc distinct du déclencheur systématique de `onResume()`.

## Pourquoi le correctif doit distinguer les intentions
Remplacer globalement APPEND_OR_REPLACE par KEEP serait dangereux : une nouvelle sauvegarde locale pendant un worker actif pourrait ne pas obtenir son passage de suivi. Il faut séparer au minimum :
- une opération « assurer la reprise » idempotente pour les événements sans nouvelle donnée (retour au premier plan, éventuellement connexion) ;
- une opération « demander un passage après modification » pour autosave et adoption ;
- une opération de récupération explicite après réparation d'un marqueur périmé.

La décision doit tenir compte de l'état réel WorkManager et des marqueurs durables, sans transformer un enqueue refusé ou échoué en statut SYNCED. Ajouter des tests de politique pour plusieurs onResume successifs, autosave pendant worker actif, adoption pendant worker actif et récupération d'un travail abandonné.

## Décision
Rapport seulement, aucun patch applicatif dans ce groupe. Le changement de politique touche plusieurs producteurs et doit être coordonné avec le contrat outbox/génération déjà relevé dans le groupe 5193–5232. Une modification isolée de la politique globale pourrait perdre une demande de sauvegarde récente.

## Vérifications
- Déclencheurs et assertions de wiring relus sur la branche.
- Les tests existants ont été lus, pas exécutés.
- Aucun lint, build, compilation, APK ou workflow Actions lancé.
- Aucune migration ni modification de données Supabase.
- `main` laissée intacte.
