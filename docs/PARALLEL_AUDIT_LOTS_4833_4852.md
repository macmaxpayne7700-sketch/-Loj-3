# Groupe 4833–4852 — reprise après interruption et cohérence des restaurations

## Périmètre
Audit statique du verrou et des générations autosave, du commit/rollback ZIP, du rechargement Compose, des restaurations cloud individuelles et groupées. Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté. Aucune donnée Supabase ou locale modifiée.

## Protections confirmées

1. **Autosaves concurrents** : les générations profil/routines sont attribuées et invalidées sous le même verrou que l'import ZIP. Les autosaves plus anciens ne peuvent pas obtenir une génération valide au milieu d'un remplacement protégé.
2. **Import ZIP** : invalide les autosaves avant et après l'import, prend un snapshot exact des préférences précédentes, réalise un commit atomique, puis tente un rollback en cas d'échec.
3. **Rollback impossible** : si l'écriture et le rollback échouent, les images nouvellement restaurées sont conservées par sécurité; le nettoyage d'orphelins s'arrête si les profils persistés ne peuvent pas être décodés.
4. **Restauration cloud groupée** : vérifie la session, l'identité du propriétaire, la limite de profils et les IDs de progression. Si une ancienne ligne cloud ne contient pas de Coach, elle efface explicitement la copie locale orpheline et marque la migration terminée.
5. **Restauration ZIP après commit** : si le rechargement de l'état Compose échoue, l'autosave reste volontairement suspendu et l'utilisateur est invité à redémarrer avant toute modification. Cela évite d'écraser les données restaurées par un ancien état mémoire.

## Défaut confirmé — restauration cloud individuelle sans progression Coach

Dans `restoreCloudPlayerProfile`, le code écrit les données Coach uniquement dans `progressionProfile?.let { ... }`. Contrairement à `restoreMissingCloudProfiles`, il n'y a pas de branche `else` qui retire `progression_profile_<id>` et fixe `progression_profile_migrated_<id>`.

Scénario :
1. Le profil local ID X contient une progression Coach.
2. Une sauvegarde cloud historique du même profil ID X ne contient pas de bloc Coach (`progressionProfile == null`).
3. L'utilisateur restaure cette sauvegarde via le chemin individuel.
4. Le profil joueur est remplacé, mais l'ancienne progression Coach locale de X reste dans les préférences.
5. Au prochain chargement, l'ancienne progression peut être associée au profil restauré, alors que le cloud n'en fournissait aucune.

C'est une incohérence avec le chemin de récupération groupée, qui efface déjà cet état orphelin. Correctif requis : dans le même `Editor` atomique que le profil et l'ownership, si la progression est absente, supprimer la clé de progression et écrire le marqueur de migration terminé. Ajouter un test de régression qui préremplit une progression locale puis restaure une ligne cloud historique sans progression. Tests à écrire, pas à exécuter avant la campagne finale.

## Décision
Rapport-only dans ce groupe : le défaut est localisé, mais la correction doit être couplée au test et à une vérification des autres chemins de restauration du même identifiant pour éviter une nouvelle divergence. Ne pas modifier le cloud ni les données utilisateur pendant l'audit.

## État
- Rapport : `docs/PARALLEL_AUDIT_LOTS_4833_4852.md`
- Aucun test/build/APK/Action lancé.
- Aucune migration SQL/RLS ou modification de données de production.
