# Groupe 2273–2292 — validation de l'enveloppe avant nettoyage

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat

L'audit du chemin `read()` a révélé un ordre d'opérations dangereux : le code consultait le journal d'acquittement et pouvait supprimer le fichier avant de vérifier que l'enveloppe JSON appartenait bien au profil et au compte demandés. Un fichier altéré avec une génération falsifiée basse pouvait donc être supprimé par le nettoyage des acquittements.

## Correctif livré

Dans `CloudProfilePendingSnapshotStore.read()` :

1. Lire l'enveloppe.
2. Valider d'abord l'identité profil/compte, la génération positive, l'horodatage non négatif, la taille et la structure JSON du payload.
3. Refuser toute enveloppe invalide sans la supprimer.
4. Seulement après validation, consulter le journal d'acquittement.
5. Nettoyer un payload uniquement s'il s'agit d'une enveloppe valide dont la génération est déjà acquittée.

Cette séquence conserve la récupération après crash pour un vrai snapshot acquitté, tout en empêchant une enveloppe étrangère ou falsifiée de déclencher une suppression.

## Test ajouté

`tamperedEnvelopeIsNotDeletedByAcknowledgementCleanup()` :
- crée un snapshot légitime ;
- simule un journal d'acquittement supérieur ;
- remplace l'enveloppe par un profil étranger et une génération falsifiée ;
- vérifie que `read()` renvoie null et que le fichier reste présent.

## Périmètre et précautions

- Un correctif de production et un test Robolectric ajoutés.
- Aucun raccordement de l'outbox au Worker ; le profil actif reste sur le chemin Compose existant.
- Aucun profil, compte, session, sauvegarde ou donnée Supabase modifié ou supprimé.
- Aucun test, build, compilation, lint, GitHub Actions ou APK exécuté.
- `main` reste inchangée.

## Suite

Poursuivre les audits de l'outbox et du transfert mono-écrivain. Le Worker ne doit pas consommer le profil actif avant une bascule coordonnée qui désactive d'abord le producteur réseau Compose.
