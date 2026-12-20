# Audit parallèle — lots 4273–4292

## Périmètre
Isolation du Coach IA entre profils : changement de compte joueur, chargement asynchrone, sauvegarde locale, migration historique, restauration ZIP/cloud et propriété des profils.

## Vérifications effectuées

### Écran Coach
- L'état principal du Coach et l'indicateur de chargement sont mémorisés avec `context` et `profileId`; les champs de formulaire et le domaine sélectionné sont également réinitialisés par identité de profil.
- Le chargement est déclenché par `LaunchedEffect(context, profileId)`. Lors d'un changement d'identité, l'écran repasse en état non chargé avant de lire les données du nouveau profil.
- Les effets de synchronisation des ressources attendent `profileLoaded` et sont indexés par `profileId`; ils ne doivent pas écrire les observations d'un profil précédent sous le nouvel identifiant.
- La sauvegarde valide l'identifiant et les horodatages, puis écrit les données et le marqueur de migration dans le même commit SharedPreferences sous le verrou commun `BackupStorageCoordinator`.
- En cas d'échec de chargement, l'écran ne valide pas un profil vide comme chargé; les actions restent désactivées tant que `profileLoaded` est faux.

### Changement de profil joueur
- `switchGameProfile` capture d'abord l'état du profil actif dans son snapshot, puis change l'identifiant actif et recharge les champs de l'autre profil.
- Le changement est refusé pendant les opérations de sauvegarde/restauration, adoption, analyse, captures et traitements qui pourraient rendre l'identité instable.
- Les autosauvegardes en attente sont invalidées avant le changement d'identité.
- Les files d'analyse et les captures en attente sont indexées par identifiant de profil.

### Migration Coach
- Les identifiants sont validés avant accès aux clés de préférences/DataStore.
- La lecture DataStore historique est faite avant l'entrée dans la section exclusive, mais la migration relit les préférences courantes sous verrou avant toute décision d'écriture. Une sauvegarde plus récente déjà présente n'est donc pas remplacée par une lecture historique tardive.
- Profil migré et marqueur de fin sont écrits atomiquement; les sources historiques restent présentes.
- Les types inattendus, données étrangères/corrompues et marqueurs invalides bloquent la migration au lieu de fusionner des données incertaines.

### Restauration et propriété
- Les chemins de restauration vérifient que l'identifiant du profil de progression correspond à celui du profil joueur.
- Les anciennes lignes cloud sans progression Coach neutralisent l'état Coach orphelin du profil cible et marquent la migration terminée, afin d'éviter une résurrection de données locales.
- Le registre de propriété valide les identifiants et échoue de manière fermée en cas de corruption; les profils invités/non revendiqués ne deviennent pas synchronisables par défaut.

## Résultat
Aucun défaut nouveau suffisamment démontré dans le périmètre de ce groupe. Aucun patch ni test redondant ajouté. Les risques de mélange entre profils sont couverts par les clés par identifiant, les effets Compose indexés par profil, les contrôles d'identité à la restauration et le verrou de sauvegarde partagé.

## Vérifications et limites
- Fichiers source relus sur `android/rebuild-from-main`.
- Aucun test, lint, compilation, build, APK ou workflow GitHub Actions exécuté; les validations dynamiques restent réservées à la campagne finale.
- Aucune opération Supabase ni mutation de données utilisateur.
