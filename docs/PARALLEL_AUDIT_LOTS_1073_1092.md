# Lots 1073–1092 — raccordement du cycle d'autosynchronisation

Date : 2026-12-15  
Branche : `android/rebuild-from-main`

## Réalisation

Le cycle d'autosynchronisation après sauvegarde locale d'un profil déjà explicitement rattaché au compte Supabase écrit maintenant dans `CloudProfileSyncStatusStore` :

- `QUEUED` avant le délai anti-rebond de 900 ms ;
- `SYNCING` juste avant la préparation et l'envoi ;
- `SYNCED` uniquement après le retour réussi de `syncGameAccountProfile` (qui applique le contrôle CAS) ;
- `CONFLICT` si le message d'échec identifie explicitement un conflit/concurrence ;
- `ERROR` pour les autres échecs.

Le magasin conserve uniquement identifiants, état, horodatage et message borné; aucun jeton ni payload n'est écrit dans ce stockage.

## Contrôles du lot (20)

1. Autosync déclenchée après commit local durable.
2. Autosync limitée aux profils explicitement possédés par la session courante.
3. Identité de compte capturée avant l'envoi.
4. Statut QUEUED persisté avant le debounce.
5. Le délai anti-rebond existant est conservé.
6. Session revalidée après le délai.
7. Imports/exports en cours bloquent toujours l'envoi.
8. Statut SYNCING persisté avant la préparation cloud.
9. Profil d'envoi débarrassé des URI locales de captures.
10. Payload profil validé.
11. Progression Coach relue depuis son stockage.
12. Identité de progression vérifiée.
13. Progression Coach validée.
14. Limite de 750 Ko conservée.
15. Envoi effectué par le repository Supabase existant.
16. Succès serveur/CAS requis avant SYNCED.
17. Échec distinct de la sauvegarde locale.
18. Erreurs enregistrées sans écraser un statut d'un autre compte.
19. Pas de jetons ni de payload dans le magasin de statut.
20. Limites et absence de tests/build documentées.

## Limites

- Le magasin est maintenant alimenté par l'autosync, mais aucune interface de consultation n'est encore raccordée.
- La file durable WorkManager n'est pas ajoutée. Un état QUEUED survit au processus mais ne déclenche pas encore une reprise après fermeture ou retour réseau.
- La classification CONFLICT s'appuie actuellement sur le message d'erreur du repository; elle devra idéalement être remplacée par un type d'erreur structuré.
- Si la session change pendant le délai, l'envoi est abandonné; le statut reste QUEUED sous l'ancien UUID et n'est pas présenté comme appartenant au nouveau compte.
- Aucun test, build, Lint, Actions ou APK lancé. Vérification statique uniquement.

## Résultat

Cycle réel d'autosynchronisation raccordé au stockage des statuts. La confirmation SYNCED dépend du succès du repository; pas de promesse de reprise automatique en arrière-plan à ce stade.
