# Groupe 3193–3212 — validation stricte des champs texte des statuts cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`  
Registre maître : [Issue #5](https://github.com/macmaxpayne7700-sketch/-Loj-3/issues/5)

## Défaut constaté

Le parseur des statuts cloud validait déjà strictement les nombres et le champ facultatif `message`. En revanche, il lisait les propriétés `profileId`, `accountId` et `state` avec `JSONObject.getString()`. Le contrat du stockage impose que ces trois propriétés soient des chaînes JSON réelles, pas des valeurs d'autres types susceptibles d'être converties.

## Correction

- Ajout de `JSONObject.getExactString(name)`, qui contrôle le type réel de la valeur.
- Application à `profileId`, `accountId` et `state`.
- Une valeur numérique, un tableau, un objet ou un booléen entraîne le rejet du statut.
- Le statut mal formé reste dans les préférences locales pour diagnostic.
- Aucun statut valide, format de stockage, flux de migration ou donnée distante n'est modifié.

## Test ajouté — non exécuté

`CloudProfileSyncStatusStoreTest.nonStringStatusIdentityAndStateFieldsFailClosedAndRemainAvailable` couvre les types non textuels dans les trois champs. Il vérifie que le statut n'est pas présenté comme valide et que le contenu brut reste conservé.

## Fichiers modifiés

- `android/app/src/main/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStore.kt`
- `android/app/src/test/java/com/landsofjail/assistant/data/CloudProfileSyncStatusStoreTest.kt`
- `docs/CLOUD_BACKUP_AUDIT.md`

## Commits

- Code : `53ddedc2495b0c0801050fb25011db0ec27c0394`
- Test : `96795356ce347293f501e1ca93fe2d5a67eecad8`
- Audit : `b487aebb5f9cd285c8b180298c2982392b73109a`

## Limites et protection des données

Tests écrits mais non exécutés. Aucun test, compilation, lint, build, workflow GitHub Actions ou APK lancé. Aucune donnée joueur, profil, capture, archive, compte, session, jeton ou contenu Supabase modifié ou supprimé. Aucun appel réseau, aucune migration et aucun changement de schéma/politique Supabase. `main` et les branches historiques restent intactes.
