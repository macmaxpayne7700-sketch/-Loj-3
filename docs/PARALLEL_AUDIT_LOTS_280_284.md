# Lots 280 à 284 — première correction CI et prochains correctifs sûrs

Branche : `android/rebuild-from-main`
HEAD avant lot : `2352064fc23a55d4766340fb227692dcc38de1f4`
Commit de correction : `6afa94f761d3141e3fe14b9a4242593b8bda11e4`
Aucun workflow, build ou test exécuté.

## Lot 280 — empêcher un faux succès sans rapports unitaires
<badge>FAIT — CODE MODIFIÉ, NON EXÉCUTÉ</badge>

Fichier : `.github/workflows/android-apk.yml`.

Ajout d'une étape après `gradle testReleaseUnitTest) :
- exige le dossier `android/app/build/test-results/testReleaseUnitTest` ;
- exige au moins un fichier XML `TEST-*.xml) non vide ;
- exige qu'au moins une suite XML annonce un nombre de tests supérieur à zéro ;
- échoue avec un message explicite si les rapports manquent ou ne prouvent aucun test exécuté.

Cette correction cible directement le risque observé dans les anciens runs où le workflow annonçait qu'aucun rapport n'avait été trouvé. Elle n'exécute rien et ne consomme pas le quota Actions.

## Lot 281 — garde de génération Alliance
**ÉTAT : À FAIRE.**

Le nettoyage d'état au changement d'alliance/compte existe, mais les actions manuelles `scope.launch` restent à associer à une clé userId/allianceId/génération. La correction doit être faite avec tests déterministes A→B, sans modifier les règles serveur R4/R5.

## Lot 282 — commit durable de l'inbox de partage
**ÉTAT : À FAIRE / RISQUE P0.**

Le booléen `SharedPreferences.commit()` de l'inbox entrante n'est pas exploité. Concevoir une reprise durable qui ne dépend pas seulement de l'état Compose, puis ajouter les tests commit=false et arrêt processus. Ne pas supprimer ni perdre les sources d'images existantes.

## Lot 283 — ZIP streaming
**ÉTAT : À FAIRE / RISQUE P0.**

Le refactor de l'export/import reste à implémenter selon la spécification lots 210–214. Les garanties SHA-256, central directory, fd.sync, rename, rollback et conservation des images doivent rester identiques.

## Lot 284 — preuves de validation
**ÉTAT : NON EXÉCUTÉ.**

Aucun test unitaire, lint, test instrumenté, build, workflow Actions ou APK n'a été lancé. Le correctif CI doit être validé uniquement dans la phase finale K/N, après que les autres blocages P0 sont prêts.

## Prochaine vague
- 285–289 : état exact des migrations et de la configuration distante (sans écriture).
- 290–294 : registre consolidé des fonctions prêtes/incomplètes/bloquées.
- 295–299 : préparer les correctifs P0 suivants, sans lancer la validation finale.

Aucune migration Supabase appliquée, aucune donnée joueur/compte/secret touchée. `main` intacte. Lots K et N réservés à la phase finale.
