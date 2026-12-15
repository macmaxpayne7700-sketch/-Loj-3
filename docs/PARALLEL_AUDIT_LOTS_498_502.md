# Lots 498 à 502 — robustesse réseau, OCR Robot et progression

Branche : `android/rebuild-from-main`
Base : `f1b3e7f10247e96b3a0901f54cc992ab3a93fb77`

## Lot 498 — erreurs de récupération des codes cadeaux

**CORRIGÉ**
- Le téléchargement de chaque catalogue utilisait `runCatching`, qui capture tous les `Throwable`, y compris l'annulation coroutine et les erreurs JVM fatales.
- Une annulation ou une erreur fatale pouvait donc être traitée comme une simple indisponibilité de source.
- Ajout de `fetchSourceResult` : les exceptions ordinaires sont isolées par source ; `CancellationException`, `VirtualMachineError`, `ThreadDeath` et `LinkageError` sont propagées.
- Les autres catalogues peuvent toujours contribuer lorsqu'une source échoue avec une exception ordinaire.

Commit : `d472319c`.

## Lot 499 — tests de non-régression du réseau

**TESTS ÉCRITS — NON EXÉCUTÉS**
- Une erreur réseau ordinaire devient un résultat d'échec associé à sa source.
- Une annulation coroutine est propagée, sans être convertie en erreur de catalogue.
- Une erreur JVM fatale de liaison est propagée.
- Aucun appel réseau réel n'est déclenché par ces tests.

Commit : `23d03f89`.

## Lot 500 — OCR Robot

**AUDITÉ — PARTIELLEMENT FONCTIONNEL**
- Le parseur reconnaît une liste fermée de noms de robots connus.
- Il peut lire niveau, puissance et rareté uniquement lorsqu'ils sont explicitement libellés sur la même ligne que l'identité.
- Il refuse d'attribuer des statistiques lorsque plusieurs robots sont détectés sur une même ligne sans géométrie OCR.
- Il ne reconstitue pas encore les compétences Robot depuis les captures ; celles-ci restent à saisir/vérifier manuellement.
- Les valeurs OCR restent marquées incertaines. Les tests existants couvrent notamment les alias, les statistiques proches, les lignes suivantes et plusieurs identités.

**BLOQUÉ POUR UNE RESTAURATION COMPLÈTE**
- Il faut des captures Robot anonymisées et annotées (identité, niveau, puissance, rareté, compétences et zones correspondantes) avant d'étendre l'association des champs. Aucun parseur spéculatif n'a été ajouté.

## Lot 501 — catalogue de progression

**AUDITÉ — SOURCE COMMUNAUTAIRE**
- Le catalogue indique explicitement une source communautaire LOJ Wiki et une date de vérification commune : `2026-11-25`.
- Au 15/12/2026, cette vérification date de 20 jours ; elle ne garantit pas que les coûts/prérequis correspondent encore à la version actuelle du jeu.
- Les tests existants encadrent des plages partielles pour plusieurs bâtiments ; les niveaux absents ne doivent pas être extrapolés.
- Les coûts inconnus ou à confirmer restent exclus des totaux connus.

**À FAIRE**
- Recontrôler les tableaux de coûts/prérequis en jeu ou sur source fiable datée, puis mettre à jour uniquement les lignes vérifiées.
- Conserver l'étiquette communautaire tant qu'aucune validation en jeu n'est disponible.

## Lot 502 — Alliance et données joueur

**AUDITÉ — AUCUNE MODIFICATION**
- Les contrôles d'accès Android s'appuient sur le rang confirmé par le serveur, pas sur un rang local sélectionné.
- Les opérations de départ d'Alliance et d'exclusion restent un chantier distinct : API/RPC transactionnels, règles R4/R5, succession du dernier R5, invitations/demandes en attente et tests de concurrence doivent être définis avant implémentation.
- Ne pas supprimer profil joueur, progression, captures, sauvegardes, jeton FCM ou historique de notifications lors d'un départ d'Alliance.

## Bilan

- **CORRIGÉ :** propagation de l'annulation et des erreurs JVM fatales pendant la collecte des codes cadeaux.
- **TESTS ÉCRITS :** tests réseau isolés, non exécutés.
- **AUDITÉ :** OCR Robot partiel, fraîcheur du catalogue de progression, permissions Alliance.
- **BLOQUÉ :** OCR Robot complet en attente d'un corpus anonymisé et annoté ; coûts de progression à revalider.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** profils, captures, sauvegardes, comptes, données cloud, secrets, migrations distantes et configuration Supabase.
- `main` intact ; lots K et N réservés à la validation finale/APK.
