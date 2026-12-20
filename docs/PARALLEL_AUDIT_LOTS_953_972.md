# Lots 953–972 — politique de première liaison compte/profil

Branche : `android/rebuild-from-main`
Base : `ae267c0ee54afd52d15132f471d964c507e3875a`
`main` reste indépendante et doit rester à `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.

## Implémentation de sécurité

### 953–960 — liaison initiale très encadrée
Ajout dans `ProfileOwnershipRegistry` de `claimGuestForNewAccount(...)`.

La méthode n'autorise la liaison automatique que si toutes les conditions sont réunies :
- profil explicitement marqué `guest` sur cet appareil ;
- identifiant du compte cible identique à la session authentifiée ;
- compte cloud déclaré vide par un appelant qui devra vérifier la liste distante ;
- confirmation explicite de l'utilisateur ;
- empreinte SHA-256 du profil identique à celle approuvée juste avant l'opération.

Elle refuse :
- un profil legacy non revendiqué (qui doit passer par l'adoption sécurisée avec ZIP vérifié) ;
- un profil appartenant à un autre compte ;
- une session différente ;
- un compte cloud déjà non vide ;
- une empreinte modifiée ou une confirmation absente.

L'opération est idempotente si le profil est déjà rattaché au même compte.

### 961–966 — tests ajoutés
Ajout de tests unitaires couvrant :
- succès pour un profil guest, compte cloud vide, même session, confirmation et empreinte stable ;
- refus des profils legacy ;
- refus d'un compte cloud non vide ;
- refus d'une empreinte modifiée ;
- refus sans confirmation ;
- refus d'une session différente ;
- conservation de l'isolation entre deux comptes.

**Statut : tests écrits, non exécutés.** Aucun résultat de compilation ou de test ne peut encore être revendiqué.

### 967–972 — limites d'intégration identifiées
Cette méthode est une règle métier testable, pas encore le branchement complet de l'écran d'inscription :
- `SupabaseAccountCard` ne reçoit pas actuellement l'ID du profil actif ;
- le flux signup ne demande pas encore une confirmation distincte de première sauvegarde ;
- le contrôle « compte cloud vide » doit être exécuté côté repository avec la session fraîche, avant d'appeler cette politique ;
- le profil principal existant est souvent legacy/non revendiqué : il ne doit pas être pris en charge sans le parcours ZIP d'adoption ;
- aucune file WorkManager ni reprise hors ligne durable n'est ajoutée dans ce groupe ;
- aucun indicateur d'état synchronisé/en attente/conflit n'est ajouté dans ce groupe.

Les boutons d'import/export ZIP locaux et cloud restent conservés.

## Fichiers modifiés
- `android/app/src/main/java/com/landsofjail/assistant/data/ProfileOwnershipRegistry.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/ProfileOwnershipRegistryTest.kt`

## Validation
- Code et tests écrits ; revue statique seulement.
- Pas de Gradle test, compilation, Lint, GitHub Actions ni APK.
- Aucun changement Supabase, SQL, RLS ou données distantes.
- `main` non modifiée.

## Prochain groupe 973–992
1. Relier le profil actif à l'écran compte sans dupliquer l'état ni exposer de secrets.
2. Vérifier la liste cloud avec l'identité de session fraîche avant toute première liaison.
3. Ajouter une confirmation claire de première sauvegarde, sans toucher aux profils legacy sans adoption vérifiée.
4. Implémenter la file de synchronisation persistante et ses états, puis ajouter les tests de reprise.
