# Groupe 2253–2272 — intégrité de l'enveloppe des snapshots en attente

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Objectif

Compléter les tests de sécurité du stockage durable de snapshots cloud, sans activer prématurément le transfert du profil actif vers WorkManager.

## Travaux réalisés

Trois tests ont été ajoutés à `CloudProfilePendingSnapshotStoreTest.kt` :

1. **Identité profil/compte de l'enveloppe** — après altération du fichier, un `profileId` ou un `accountId` interne qui ne correspond pas à la clé attendue doit provoquer un refus de lecture. Le fichier reste sur disque pour éviter une suppression silencieuse.
2. **Métadonnées invalides** — un `savedAtMs` négatif est rejeté ; le fichier invalide est conservé pour diagnostic/récupération.
3. **Journal d'acquittement en avance** — si le journal durable confirme une génération supérieure au snapshot resté sur disque, ce payload ancien n'est plus exposé. La génération suivante est allouée au-dessus de la valeur acquittée.

## Résultat

- Trois tests de non-régression ajoutés.
- Aucun changement de code de production.
- Aucun raccordement de l'outbox au Worker et aucun basculement du producteur réseau Compose.
- Le Worker continue de synchroniser uniquement les profils secondaires explicitement possédés par le compte ; le profil actif reste exclu.
- Aucun profil, compte, session, sauvegarde utilisateur ou donnée Supabase modifié ou supprimé.

## Validation différée

Les tests ont été écrits mais **non exécutés**. Aucun test global, compilation, build, lint, GitHub Actions ou APK n'a été lancé conformément à la séquence demandée.

## État des branches

Travail limité à `android/rebuild-from-main`. La branche `main` n'a pas été modifiée.

## Étape suivante

Poursuivre l'audit des invariants de l'outbox et préparer une bascule mono-écrivain vérifiable. Aucun consommateur Worker ne doit être activé pour le profil actif tant que l'appel réseau Compose n'est pas retiré de façon coordonnée.
