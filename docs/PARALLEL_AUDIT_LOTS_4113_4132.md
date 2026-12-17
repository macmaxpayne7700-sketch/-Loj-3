# Groupe 4113–4132 — audit migrations, propriété et intégrité des sauvegardes

## Périmètre vérifié

- `ProgressionProfileMigration.kt` : migration DataStore par profil, anciennes SharedPreferences et inventaire Forticlad.
- `LegacyProfileMigration.kt` : transition du modèle historique plat vers les profils.
- `ProfileOwnershipRegistry.kt` et `ProfileOwnershipStore.kt` : attribution, adoption, validation et persistance des propriétaires.
- `BackupStorageCoordinator.kt` : sérialisation des accès locaux.
- `PlayerProfileBackupArchive.kt` : capture cohérente, export, validation et import ZIP.
- Tests existants : migration historique, propriété, coordination de stockage et archives.

## Résultats de l'audit

### Migration Coach par profil

- Les identifiants de profil sont validés avant accès aux magasins historiques.
- Les marqueurs de migration sont strictement typés; une valeur de type inattendu interrompt la migration sans supprimer les sources.
- Les données actuelles mal formées ou associées à un autre profil ne sont pas remplacées par une valeur vide.
- Les DataStore historiques sont mis en cache par chemin de fichier avec accès synchronisé au cache, évitant la création concurrente de plusieurs instances pour le même fichier.
- Le verrou de coordination protège la lecture/modification du profil cible; l'export ZIP appelle la variante prévue pendant qu'il détient déjà ce verrou.
- Les inventaires Forticlad ne sont importés que lorsque les stocks confirmés correspondants sont absents; les valeurs invalides interrompent la migration et restent disponibles dans leur source.
- Un checkpoint de migration est écrit même pour une absence de données historiques lors de l'export, afin qu'une restauration sur un autre appareil ne réimporte pas de données locales obsolètes.

Aucun défaut nouveau n'a été démontré dans ce chemin.

### Migration du modèle historique

- Les collections sont plafonnées à 100 profils et les identifiants invalides ou dupliqués sont refusés.
- Le marqueur de migration complète et le marqueur de blocage après restauration sont strictement typés.
- Une restauration ZIP autoritaire peut bloquer la fusion des anciennes préférences de destination.
- Les valeurs historiques de type inattendu sont mises en quarantaine avant usage d'une valeur de repli.
- Les chaînes JSON corrompues en quarantaine bloquent la migration automatique tant que leur récupération n'est pas résolue.
- Les champs historiques sont fusionnés indépendamment afin qu'un champ déjà renseigné n'empêche pas la récupération des autres.
- Le profil migré et son marqueur de fin sont persistés dans le même commit; les sources historiques ne sont pas supprimées.

Aucun défaut nouveau n'a été démontré.

### Propriété des profils

- Un registre absent ne transforme pas un profil existant en profil appartenant au compte connecté : il reste non revendiqué.
- Les profils invités ne sont pas synchronisables avant une adoption autorisée.
- Les UUID de compte, identifiants de profil et marqueurs sont validés; un registre corrompu bloque les opérations au lieu d'attribuer un propriétaire par défaut.
- Les chemins d'adoption exigent les preuves et confirmations adaptées; une adoption refusée ne peut pas être persistée.
- Une restauration cloud n'attribue la propriété qu'au compte authentifié correspondant et ne réattribue pas un profil déjà détenu par un autre compte.
- Les marqueurs de propriété et les profils restaurés peuvent être écrits dans le même SharedPreferences.Editor et deviennent visibles au même commit.

Aucun défaut nouveau n'a été démontré.

### Coordination et archives ZIP

- `BackupStorageCoordinator` sérialise les opérations exclusives et permet la réentrance attendue.
- L'export lit une photographie des préférences, migre les données Coach avant de constituer le snapshot final, valide les profils, les images et les limites de taille.
- Les images sont dédupliquées par empreinte et préparées dans des fichiers temporaires; l'archive complète est vérifiée avant de remplacer la destination.
- L'import vérifie les entrées, chemins, tailles, manifestes, empreintes et données avant publication; les préférences sont restaurées avec un mécanisme de rollback.
- Les secrets d'authentification ne sont pas exportés et les données de quarantaine empêchent une sauvegarde qui masquerait des données historiques non récupérées.

Aucun défaut nouveau n'a été démontré dans les chemins examinés.

## Décision

Aucun changement de code ni test supplémentaire n'a été ajouté dans ce groupe. Les mécanismes existants couvrent déjà les scénarios ciblés et un patch sans défaut reproductible ajouterait du risque sans bénéfice démontré.

## Vérifications différées

Les fichiers et tests ont été inspectés statiquement via GitHub. Aucun test, lint, compilation, build, APK ou workflow GitHub Actions n'a été lancé. La campagne complète reste différée jusqu'à la fin des audits, conformément à la consigne.
