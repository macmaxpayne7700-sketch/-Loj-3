# Groupe 4993–5032 — isolation des données partagées entre profils

## Périmètre
Audit croisé des données Coach IA, objectifs SvS, captures et files OCR, historiques, routines, import/export ZIP, restauration cloud et changement de profil. Objectif : détecter les préférences globales qui pourraient être attribuées au mauvais profil.

## Résultat
Aucun nouveau défaut d'isolation n'a été confirmé dans les chemins examinés. Les invariants observés sont documentés ci-dessous et couverts par des tests de câblage ajoutés (non exécutés).

## Invariants confirmés

### Coach IA et progression
- La progression est persistée sous `progression_profile_<profileId>`, avec un marqueur de migration distinct par profil.
- Le modèle `ProgressionPlayerProfile` porte son propre `profileId`; les enveloppes cloud valident que cet ID correspond au profil joueur transporté.
- Les objectifs, niveaux, stocks et observations appartiennent au profil; les migrations historiques SvS déplacent les anciennes préférences globales uniquement vers le profil actif, puis retirent les clés legacy dans le même commit.
- Le snapshot ZIP autorise explicitement les clés de progression par profil, valide leur identité, puis remplace l'ensemble des clés de progression locales dans le cadre de la restauration complète de tous les profils.

### Captures et files d'analyse
- La file OCR persistante est nommée `queue_<profileId>`; chargement et sauvegarde refusent les IDs de profil invalides.
- L'inbox durable de captures est distincte par profil (`pending_screen_captures_<profileId>`), avec quarantaine elle aussi rattachée au profil.
- L'écran de consentement mémorise le profil demandé avant l'affichage du dialogue système et transmet cet ID au service.
- Le service valide l'ID reçu, publie le payload avec son `profileId` d'origine et ajoute l'URI dans l'inbox de ce même profil.
- Le composable ne draine le payload que lorsque son profil d'origine est actif. Si l'utilisateur change de profil pendant le consentement, la capture reste donc en attente pour le profil initial.
- Le changement de profil est bloqué pendant les phases de staging, d'analyse, de revue et lorsqu'une capture attend encore d'être traitée. Les autosauvegardes en attente sont invalidées avant le changement.

### ZIP et restauration
- L'archive est une sauvegarde cohérente de l'ensemble des profils, et non un mécanisme de fusion de données d'un profil vers un autre.
- Les files de captures/inboxes non résolues bloquent export/import afin d'éviter de perdre ou de transférer une capture non finalisée.
- L'import remplace les préférences de progression locales autorisées, et le rollback restaure les valeurs précédentes en conservant leur type.
- Les captures restaurées sont vérifiées dans le stockage privé avant que leurs références ne soient acceptées.

### Préférences globales
- `routine_items_v1` reste une préférence globale : le modèle Android actuel des routines correspond à des minuteries/rappels génériques, pas à une progression de compte de jeu. Aucun rattachement automatique à un profil n'est introduit.
- Le catalogue de codes cadeaux reste un cache public global.
- Ces deux espaces sont donc distincts des données personnelles du Coach IA et des profils de jeu. Si le produit décide ultérieurement que les routines doivent être propres à chaque compte de jeu, il faudra une migration de schéma explicite plutôt qu'un simple changement de clé.

## Tests ajoutés
`ProfileScopedDataIsolationTest.kt` vérifie :
- clés de file OCR indexées par profil;
- conservation du profil choisi avant le consentement de capture;
- inbox et payload attachés au profil d'origine;
- progression Coach indexée par profil;
- remplacement cohérent des préférences de progression pendant une restauration ZIP complète.

Tests écrits mais non exécutés, conformément à la consigne d'attendre la fin de tous les groupes.

## Limites et actions
- Aucun nouveau correctif applicatif n'était justifié par les éléments observés dans ce périmètre.
- Aucun changement Supabase, SQL, RLS ou données de production.
- Aucun test, lint, compilation, build, APK ou GitHub Actions exécuté.
- Les tests ajoutés sont des tests de câblage source; ils devront être complétés par les tests d'intégration et la campagne globale en fin de chantier.

## Commits
- Tests : `b3b48afda5c8c37af40f592537d9fd99c55fe9e4`
