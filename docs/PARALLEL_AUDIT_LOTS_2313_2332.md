# Groupe 2313–2332 — validation stricte des horodatages du statut cloud

Date : 16 décembre 2026  
Branche : `android/rebuild-from-main`

## Constat

Le statut de synchronisation persisté dans SharedPreferences était décodé avec `JSONObject.getLong("updatedAtMs")`. Cette conversion permissive peut accepter des chaînes numériques ou tronquer des fractions. Un statut malformé pourrait donc être interprété comme un état valide avec une date altérée.

## Correctif

- Ajout de `JSONObject.getExactLong(name)` au `CloudProfileSyncStatusStore`.
- Le champ `updatedAtMs` doit être un nombre JSON entier exact représentable par un `Long`.
- Les chaînes, fractions et dépassements de capacité font échouer le parsing.
- Le parsing reste fail-closed : `read()` renvoie `null` et la valeur persistée n'est pas effacée.

## Test ajouté

`statusTimestampRejectsStringsFractionsAndOverflow()` couvre :
1. horodatage sous forme de chaîne ;
2. horodatage fractionnaire ;
3. valeur supérieure à `Long.MAX_VALUE`.

Le test vérifie que chaque statut est refusé et conservé dans les préférences.

## Périmètre et limites

- Production : `CloudProfileSyncStatusStore.kt`.
- Test : `CloudProfileSyncStatusStoreTest.kt`.
- Aucune modification du Worker, de Compose, des transitions de statut, des comptes ou de Supabase.
- Tests ajoutés mais non exécutés ; aucun build, compilation, lint, Actions ou APK lancé.
- `main` reste inchangée.

## Suite

Continuer l'audit des invariants du statut et de son cycle de vie, puis reprendre les chantiers UI/Coach/captures et localisation. La bascule de l'outbox active reste bloquée jusqu'à une transition mono-écrivain vérifiée.
