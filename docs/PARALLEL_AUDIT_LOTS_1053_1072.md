# Lots 1053–1072 — audit et durcissement des statuts cloud

Date : 2026-12-15  
Branche : `android/rebuild-from-main`

## Contrôle effectué

Le dépôt contient maintenant `CloudProfileSyncStatusStore` dans le package `data`. Il conserve un statut local par profil et le lie à l'UUID du compte. Les cinq états sont QUEUED, SYNCING, SYNCED, CONFLICT et ERROR.

L'écran `CloudPlayerProfileBackupCard` effectue actuellement des opérations cloud à la demande et affiche un état temporaire pendant l'opération. Il ne consomme pas encore le magasin de statuts persistants. La sauvegarde automatique visible dans l'application n'est donc pas encore garantie après fermeture.

## Correction réalisée dans ce groupe

- La lecture d'un statut vérifie maintenant que le champ `profileId` stocké correspond exactement à la clé de profil demandée.
- Un enregistrement incohérent est rejeté (retourne null), au lieu d'être présenté sous l'identité du profil demandé.
- Ajout d'un test de régression qui injecte un statut avec un identifiant interne différent de la clé et vérifie le rejet.

## 20 contrôles du groupe

1. Vérification du HEAD de branche avant modification.
2. Vérification que `main` est restée distincte et intacte.
3. Confirmation du package réel `data` du magasin.
4. Contrôle de la validation de l'UUID du compte.
5. Contrôle de la validation de l'identifiant de profil.
6. Contrôle du filtrage des statuts d'un autre compte.
7. Contrôle du traitement des JSON corrompus.
8. Contrôle de la persistance synchrone du statut.
9. Contrôle de la séparation des cinq états.
10. Contrôle du message borné en longueur.
11. Contrôle de l'horodatage non négatif.
12. Détection d'une absence de vérification du profileId interne.
13. Ajout de la vérification d'identité interne.
14. Ajout du test de falsification d'identité.
15. Contrôle du bouton de sauvegarde cloud manuelle.
16. Contrôle de la vérification de propriété avant envoi.
17. Contrôle de la limite de taille du payload cloud.
18. Confirmation que l'UI n'est pas encore raccordée au magasin persistant.
19. Confirmation qu'aucun Worker WorkManager n'est encore intégré.
20. Documentation des limites et de la prochaine étape.

## Limites restantes

- Aucun raccordement de ce statut à l'interface dans ce groupe.
- Aucun travail WorkManager ajouté : l'authentification Supabase est détenue par le repository et doit être relue au moment de chaque exécution; un worker ne doit jamais persister de jeton.
- Pas de file de payloads en attente : le futur worker devra relire le profil local courant, revérifier l'UUID de session et la propriété, puis utiliser le mécanisme CAS existant.
- Aucun test, build, Lint, GitHub Actions ou APK lancé.

## Résultat

Correction et test de régression ajoutés au code. Vérification statique uniquement; compilation et exécution des tests restent à faire lors de la campagne globale demandée.
