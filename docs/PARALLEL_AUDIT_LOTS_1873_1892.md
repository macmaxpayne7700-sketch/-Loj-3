# Groupe 1873–1892 — synchronisation cloud persistante et garde-fous multi-comptes

Date : 16/12/2026
Branche : `android/rebuild-from-main`

## Travaux réalisés

### 1873–1878 — file cloud persistante
- Ajout de WorkManager (`work-runtime-ktx 2.10.1`).
- Nouveau `CloudProfileAutoSyncWorker`, déclenché après une authentification réussie et au retour dans l'application.
- Travail unique par UUID Supabase, réseau connecté obligatoire, reprise exponentielle après erreurs réseau/serveur temporaires.
- Seul l'UUID du compte est placé dans les données WorkManager ; aucun jeton d'accès ou de renouvellement n'est persisté dans la file.

### 1879–1882 — coordination avec la sauvegarde existante
- Le flux Compose synchronisait déjà le profil actif après sa sauvegarde locale, avec un délai de regroupement de 900 ms.
- Le Worker traite les autres profils appartenant explicitement au compte ; il ignore le profil actif pour éviter une course avec la synchronisation au premier plan.
- Les profils invités et historiques non rattachés restent exclus. Aucune adoption automatique et aucun effacement local.
- Le Worker vérifie l'identité de session avant le traitement et avant chaque profil envoyé ; la méthode Supabase revérifie encore l'identité lors de l'écriture.

### 1883–1886 — reprise et conflits
- Les statuts sont mis à jour avec les états QUEUED, SYNCING, SYNCED, CONFLICT ou ERROR.
- Les erreurs réseau, délais dépassés et réponses HTTP 5xx sont réessayés.
- Les conflits de révision et changements de compte ne sont pas réessayés automatiquement.

### 1887–1890 — régressions ajoutées
- Tests source-level couvrant l'identité de compte, les contraintes réseau, le backoff, l'absence de jetons dans les données de travail, l'exclusion du profil actif et des profils non rattachés, ainsi que la politique de reprise.
- Tests ajoutés mais non exécutés conformément à la séquence convenue.

### 1891–1892 — sécurité et limites
- Le Worker prépare son snapshot sous le verrou commun des sauvegardes.
- Il réutilise les validateurs de payload et de progression déjà employés par l'export cloud.
- Il ne synchronise pas les captures/images ni les données ZIP complètes : ce Worker couvre les profils de jeu et leur progression Coach.

## Limites restantes
1. Le profil actif continue d'utiliser le flux autosave Compose existant ; son envoi n'est pas encore déplacé dans WorkManager. À la réouverture, le flux local se relance et le Worker traite les profils inactifs rattachés.
2. Les profils invités/historiques doivent être explicitement associés ou restaurés avant d'être synchronisables.
3. Il reste à tester sur appareils réels : fermeture forcée pendant transfert, changement de compte, réseau coupé/rétabli, conflit multi-appareils et reprise après redémarrage.
4. Le statut visuel de la file WorkManager reste à relier à l'interface de sauvegarde.

## Validation
- Inspection statique et modifications de code uniquement.
- Aucun test, build, lint, APK ou workflow GitHub Actions exécuté.
- Aucune donnée, table, règle RLS, compte ou archive Supabase modifié.
- `main` non modifiée.
