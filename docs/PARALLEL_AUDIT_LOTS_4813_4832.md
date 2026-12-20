# Groupe 4813–4832 — migrations Coach/SvS et compatibilité ZIP

## Périmètre
Relecture de `ProgressionProfileMigration`, `LegacyProfileMigration`, du codec ZIP et des chemins de démarrage/restauration dans `LandsOfJailApp`. Audit statique uniquement : aucun test, lint, build, APK, workflow Actions ou changement Supabase.

## Protections confirmées

1. **Migration Coach par profil** : les clés `progression_profile_<profileId>`, marqueurs `progression_profile_migrated_<profileId>` et DataStore historique sont traités par identifiant de profil. Les sources invalides ou associées à un autre profil interrompent la migration sans suppression.
2. **Checkpoint de migration** : écriture du profil migré et du marqueur dans la même transaction SharedPreferences. Un marqueur mal typé ou un blocage de migration interrompt la reprise plutôt que de réimporter des valeurs anciennes.
3. **Export** : `loadForBackup` migre les données Coach par profil sous le verrou de sauvegarde avant de prendre le snapshot final des préférences.
4. **Préparation SvS** : les nouvelles archives incluent un snapshot de progression locale, même vide. À l'import, les clés de destination concernées sont remplacées/effacées à partir de ce snapshot; le rollback restaure les valeurs et types d'origine.
5. **Ancienne migration de profil** : `legacy_profile_migration_complete_v1` et `legacy_profile_migration_blocked_v1` empêchent la réapparition automatique de données legacy après une migration ou une restauration ZIP.
6. **Import ZIP** : profils, profil actif, historique global Gorille, préférences Coach/SvS prises en charge et routines sont engagés dans un remplacement local atomique, avec retour arrière si le commit échoue.

## Limites confirmées

### A. Archives ZIP anciennes sans snapshot SvS/Coach
Le champ `localProgressPreferencesJson` est nullable pour compatibilité. Si une archive ancienne ne le contient pas, l'import n'appelle pas `applyLocalProgressPreferences` : les clés locales historiques de destination peuvent donc rester présentes. C'est un compromis de compatibilité, mais l'interface doit distinguer « champ absent dans une ancienne archive » de « snapshot vide ». Ne pas effacer ces données sans avertissement, car elles peuvent être les seules données récupérables de l'appareil.

### B. Historique Gorille toujours global
L'export choisit encore `gorilla_damage_log_v1` lorsqu'il est non vide, sinon `activeProfile.gorillaRuns`. L'import restaure `gorillaDamageLog` dans cette clé globale. Le modèle de profil possède pourtant `gorillaRuns`. La double source reste un risque réel de mélange entre profils et devra être corrigée de bout en bout.

### C. Progression cloud absente
Les anciennes lignes cloud sans bloc de progression restent décodables avec `progressionProfile = null`. Elles ne doivent pas être présentées comme une restauration complète du Coach. L'import ZIP n'est pas concerné par ce format cloud, mais la même règle de transparence doit être appliquée à l'expérience de restauration.

## Décision
Aucun patch applicatif dans ce groupe : les migrations actuelles ont plusieurs garde-fous transactionnels; les deux sujets restants nécessitent une politique de compatibilité explicite et une correction transversale (Gorille, et archives historiques sans snapshot). La prétention d'un défaut SvS pour toutes les archives est trop large : les archives récentes transportent un snapshot vide explicite et effacent bien les anciennes clés de destination; la réserve porte sur les archives historiques où le champ est absent.

Aucune donnée locale, migration SQL, politique RLS ou donnée de production n'a été modifiée.
