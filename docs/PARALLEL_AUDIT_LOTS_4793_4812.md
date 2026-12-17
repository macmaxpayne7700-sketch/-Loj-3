# Groupe 4793–4812 — cohérence des profils entre local, ZIP et cloud

## Périmètre contrôlé
Relecture du modèle `SavedPlayerProfile`, de l'enveloppe cloud `CloudGameAccountProfilePayload`, du plan de restauration cloud, du validateur de payload, du codec de progression et du chemin ZIP export/import. Aucun test, build ou appel de migration de production n'a été exécuté.

## Protections confirmées

1. **Identité dans les archives ZIP** — l'export et l'import valident le nombre de profils, les identifiants, les doublons et les noms; l'identifiant actif doit appartenir à la liste restaurée.
2. **Intégrité de l'archive** — manifeste versionné, empreintes SHA-256, rejet des entrées non déclarées, limites de taille et validation des références d'images avant publication.
3. **Restauration cloud** — les lignes dupliquées pour un même identifiant sont rejetées plutôt que choisies arbitrairement; propriétaire, ID, nom, taille, profil et progression sont contrôlés avant ajout.
4. **Enveloppe cloud** — les anciennes lignes contenant directement le JSON du profil restent lisibles; une enveloppe marquée mais mal formée n'est pas réinterprétée comme ancien format. La progression incluse doit avoir le même `profileId` que le profil joueur.
5. **Progression Coach** — le modèle impose actuellement `schemaVersion == 2`; les champs optionnels ont des valeurs par défaut explicites. Le validateur cloud borne les collections, identifiants et horodatages.

## Risques et limites confirmés

### A. Historique Gorille toujours en double source
Le profil possède `gorillaRuns`, mais l'export ZIP lit également `gorilla_damage_log_v1` et donne priorité à cette clé globale si elle n'est pas vide. L'import ZIP réécrit cette même clé globale. Cela confirme le défaut d'isolation déjà signalé au groupe 4733–4752 : les données de l'historique ne sont pas encore entièrement déterminées par le profil exporté/restauré. Aucun correctif partiel n'est publié ici, car le chargement, l'autosave, l'import ZIP et la restauration cloud doivent être migrés ensemble.

### B. Compatibilité cloud historique sans progression
Une ancienne ligne cloud qui contient seulement `SavedPlayerProfile` est décodée avec `progressionProfile = null`. Le code préserve alors le comportement de compatibilité; il ne transporte pas magiquement les données Coach d'un appareil à l'autre. Il faut donc conserver cette distinction dans l'interface et la réconciliation : absence de bloc historique ne doit pas être présentée comme une progression restaurée. Le code de décodage actuel n'assimile pas un payload enveloppé mal formé à un ancien profil.

### C. Version du format ZIP
Le manifeste ZIP est actuellement strictement limité à la version 1. C'est un comportement fail-closed utile : un format inconnu est rejeté plutôt que chargé avec des valeurs par défaut potentiellement destructrices. En revanche, toute évolution future de `BackupPayload` doit prévoir une stratégie explicite de migration/versionnement; ne pas ajouter silencieusement de champs obligatoires en conservant la même version.

## Décision
**Groupe d'audit, sans patch applicatif.** Les contrôles d'identité et d'intégrité sont présents et cohérents sur les chemins examinés. Les deux sujets à garder dans le registre de correction sont :
- terminer l'unification de l'historique Gorille par profil (déjà connu);
- traiter explicitement les profils cloud historiques sans progression comme « progression non fournie », sans prétendre qu'ils contiennent un état Coach complet.

Aucune donnée Supabase, migration, règle RLS ou donnée locale n'a été modifiée. Aucun test, lint, compilation, build, APK ou GitHub Actions n'a été lancé.
