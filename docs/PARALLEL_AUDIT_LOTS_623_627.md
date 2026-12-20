# Lots 623 à 627 — finalisation de reprise cloud et conservation locale

Branche : `android/rebuild-from-main`
Périmètre : audit ciblé du transfert ZIP, de la restauration et de la boîte de réception des captures.
Base examinée : HEAD `00e7d3aafb923bcf68c60d562562df94ffdede5a`.

## Lot 623 — clôture du point de reprise TUS après changement de compte

**FAIT — correction de code intégrée.**

Dans `SupabaseAuthRepository.kt`, la vérification de l'archive dans l'historique cloud était suivie d'un effacement du checkpoint chiffré sans verrouiller la session pendant cette dernière opération. Un changement de compte dans cette fenêtre pouvait effacer le checkpoint du transfert précédent.

Correction :
- nouvelle méthode `finalizePendingArchiveUpload` ;
- acquisition de `sessionRefreshMutex`, le même verrou que connexion/déconnexion/renouvellement ;
- contrôle du même `user_id` immédiatement avant l'effacement ;
- suppression du ZIP temporaire de reprise seulement après le contrôle et l'effacement réussi ;
- utilisée pour l'envoi initial et les deux chemins de reprise, y compris l'archive déjà finalisée côté serveur.

Commits code : `814ef1fd3e190ab60766e3266a2c94695223aac6`, puis `391fb9366372c5566c2cfaac1d7fd352d6d9837a`.

**Limite restante :** aucun test d'intégration n'a été exécuté pour injecter un changement de compte exactement pendant la clôture. Les tests existants de prédicat d'identité ne prouvent pas à eux seuls cette exclusion mutuelle.

## Lot 624 — reprise TUS et intégrité du ZIP

**AUDITÉ — code présent, non exécuté.**

- checkpoint chiffré AES-GCM ;
- identité du compte contrôlée pendant la reprise et les requêtes TUS ;
- fichier source contrôlé par chemin privé, taille et SHA-256 ;
- offset confirmé côté serveur avant reprise et après réponse ambiguë ;
- checkpoint conservé si l'historique ne confirme pas le même chemin, la même empreinte et la même taille.

Les tests TUS existants sont présents mais n'ont pas été lancés.

## Lot 625 — import ZIP et restauration cloud

**AUDITÉ — protections présentes, appareil non validé.**

- téléchargement vers un nouveau fichier ZIP du cache privé ;
- limites de taille, SHA-256 et taille exacte vérifiés avant restitution ;
- changement de compte pendant le téléchargement rejeté et fichier temporaire supprimé ;
- import sous verrou exclusif, invalidation des autosaves avant/après ;
- garde finale de capture/queue exécutée sous le verrou avant lecture de l'archive.

Le test de restauration téléphone → tablette reste à faire sur appareils réels.

## Lot 626 — boîte de réception des captures

**AUDITÉ — correction antérieure présente.**

La consommation retire uniquement les URI du lot confirmé durable ; elle recharge la boîte de réception la plus récente sous verrou et conserve les nouvelles captures arrivées pendant le traitement. Un échec de commit laisse les éléments à récupérer et affiche un avertissement.

## Lot 627 — validation et risques résiduels

**À FAIRE / BLOQUÉ PAR VALIDATION RÉELLE.**

1. Ajouter un test d'intégration/fault injection pour le changement de compte au moment exact de la finalisation TUS.
2. Exécuter les tests unitaires/Robolectric lors de la phase finale autorisée.
3. Faire le transfert complet téléphone → tablette et contrôler profils, progression Coach, héros, robots, ressources, Alliance, routines et captures.
4. Ne pas supprimer les données du téléphone source avant comparaison et validation complète.

## Ce qui n'a pas été fait

- Aucun test, lint, build, workflow GitHub Actions ou APK lancé.
- Aucune migration ou modification distante Supabase.
- Aucune donnée joueur, capture, sauvegarde cloud, session ou secret supprimé/modifié.
- Branche `main` non touchée.
- Quota Actions et phases K/N réservés.

Statuts : un correctif de code intégré ; audits documentaires pour les autres contrôles ; tests et validation sur appareils toujours en attente.
