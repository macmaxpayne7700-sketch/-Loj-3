# Groupe parallèle — lots 1773 à 1792
## Isolation des statuts de sauvegarde cloud par compte

Branche : `android/rebuild-from-main`

### Constat

Le stockage local `CloudProfileSyncStatusStore` utilisait une clé basée uniquement sur l'identifiant local du profil (`profile:<profileId>`). Pourtant, le statut contient également l'identifiant Supabase du compte. Deux comptes distincts utilisant le même identifiant de profil local pouvaient donc remplacer l'état QUEUED/SYNCING/SYNCED/CONFLICT/ERROR l'un de l'autre.

Le défaut concernait les métadonnées locales de statut. Aucun payload de profil, jeton d'authentification, fichier ZIP ou donnée Supabase n'a été modifié.

### Travaux réalisés

1. Vérification de la portée de la clé de stockage existante.
2. Confirmation que l'identité de compte est déjà présente dans le modèle Status.
3. Vérification de la validation des identifiants Supabase.
4. Introduction d'une clé composée profil + compte.
5. Validation de l'identifiant de profil avant lecture/écriture.
6. Validation de l'identifiant de compte avant lecture/écriture.
7. Écriture des nouveaux statuts sous leur clé propre au compte.
8. Lecture prioritaire du statut propre au compte connecté.
9. Refus d'afficher un statut dont le compte embarqué ne correspond pas.
10. Conservation de la distinction entre QUEUED et SYNCING.
11. Conservation de la distinction entre SYNCED, CONFLICT et ERROR.
12. Conservation de la limite de longueur du message.
13. Conservation de l'horodatage non négatif.
14. Ajout d'une migration à la lecture pour les anciennes clés profil-seul.
15. Migration uniquement si l'identifiant de compte historique correspond au compte connecté.
16. Suppression de l'ancienne clé uniquement après migration persistée avec succès.
17. Conservation d'une ancienne entrée étrangère sans la présenter au mauvais compte.
18. Modification de clear pour supprimer uniquement le statut du couple profil/compte demandé.
19. Ajout d'un test de coexistence de deux comptes sur le même profil.
20. Ajout de tests de migration historique et de suppression isolée.

### Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`

### Vérifications ajoutées — non exécutées

Les tests couvrent notamment :
- deux comptes sur le même profil avec des états/messages différents ;
- persistance après recréation du store ;
- migration d'une ancienne clé uniquement pour son compte propriétaire ;
- rejet d'une identité de profil incohérente ;
- rejet d'un identifiant de compte invalide ;
- suppression d'un statut sans toucher aux autres comptes ou profils ;
- distinction entre succès, conflit et erreur.

Les tests n'ont pas été exécutés conformément à la consigne de différer la validation globale jusqu'à la fin des groupes. Aucun build, lint, APK ou workflow Actions n'a été lancé.

### Hors périmètre volontaire

- Aucune modification de Supabase, SQL, RLS ou stockage distant.
- Aucun changement des profils, des captures, des archives ZIP ou des données utilisateur.
- Aucun changement de `main`.
- Aucun changement de chaînes UI : les sept langues FR/EN/DE/TR/RU/ZH/IT restent inchangées.

### Suite

Le prochain lot pourra traiter le déclenchement automatique de la sauvegarde et la reprise réseau, après audit du chemin réel de synchronisation. Cette correction sécurise l'identité du statut local mais ne prétend pas, à elle seule, activer la sauvegarde automatique.
