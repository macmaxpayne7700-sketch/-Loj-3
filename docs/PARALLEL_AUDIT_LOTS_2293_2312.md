# Groupe 2293–2312 — validation numérique stricte de l'enveloppe

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat

Le parseur utilisait `JSONObject.getLong()` pour les champs `generation` et `savedAtMs`. Cette API peut convertir une chaîne numérique ou tronquer une valeur décimale, alors que ces champs sont des entiers signés exacts dans le format de stockage.

## Correctif

- Ajout de `JSONObject.getExactLong(name)`.
- La valeur JSON doit être un nombre.
- `BigDecimal(value.toString()).longValueExact()` refuse les fractions et les dépassements de capacité.
- `read()` utilise cette conversion stricte avant de valider l'identité et avant toute décision de nettoyage liée à l'acquittement.
- Toute enveloppe invalide reste sur disque pour diagnostic/récupération.

## Test ajouté

`numericEnvelopeFieldsRejectStringsAndFractionalValues()` vérifie quatre cas :
- génération encodée comme chaîne ;
- génération fractionnaire ;
- horodatage encodé comme chaîne ;
- horodatage fractionnaire.

Dans chaque cas, la lecture doit renvoyer `null` et conserver le fichier.

## Périmètre

- Correctif de production dans `CloudProfilePendingSnapshotStore.kt`.
- Test Robolectric ajouté dans `CloudProfilePendingSnapshotStoreTest.kt`.
- Aucun changement du producteur Compose ni du Worker.
- Aucun profil, compte, session, sauvegarde ou contenu Supabase modifié ou supprimé.
- Aucun test, build, compilation, lint, GitHub Actions ou APK exécuté.
- Branche `main` inchangée.

## Suite

Poursuivre la sécurisation du format durable et la préparation de la bascule mono-écrivain. Le Worker ne doit toujours pas consommer l'outbox du profil actif tant que le chemin réseau Compose n'est pas désactivé de façon coordonnée.
