# Groupe 2513–2532 — validation de l'inbox des captures

## Objectif
Renforcer l'entrée persistante des captures MediaProjection afin qu'une valeur corrompue, surdimensionnée ou ambiguë ne soit pas interprétée comme un chemin de fichier local valide. Préserver le comportement de récupération : les entrées valides d'une liste peuvent être conservées même si d'autres lignes sont corrompues.

## Modifications
- `android/app/src/main/java/com/landsofjail/assistant/capture/CaptureInboxValueParser.kt`
  - Ajout d'une limite d'un méga-caractère sur l'inbox persistante avant le décodage JSON ou URI. La vérification utilise la longueur de la chaîne, sans créer de copie UTF-8 d'une entrée potentiellement énorme.
  - Validation stricte des URI : schéma `file`, URI hiérarchique, chemin absolu, sans autorité distante, query, fragment ni caractères de contrôle.
  - Les valeurs relatives comme `file:relative.jpg` et les URI `file://hôte/...` sont refusées.
  - Les listes JSON continuent à conserver les lignes locales valides et à signaler séparément les lignes invalides.
- `android/app/src/test/java/com/landsofjail/assistant/capture/CaptureInboxValueParserTest.kt`
  - Tests ajoutés pour les URI relatives, les autorités distantes, les query/fragment et les inbox surdimensionnées.

## Pourquoi
Le parseur précédent acceptait certaines URI de schéma `file` qui n'identifiaient pas un chemin local absolu. Les files de captures alimentent aussi les routines de nettoyage des fichiers orphelins : une validation plus stricte évite qu'une valeur persistée ambiguë soit traitée comme une référence locale fiable. La limite borne également le travail de parsing sur une préférence corrompue.

## Validation et limites
- Tests unitaires ajoutés, **non exécutés** conformément à la consigne de différer la validation globale.
- Aucun build, lint, workflow GitHub Actions ou APK lancé.
- Aucune suppression de capture, aucun profil, aucune sauvegarde et aucune donnée Supabase modifiés.
- Ce lot durcit le parsing de l'inbox ; il ne remplace pas la vérification finale sur appareil des captures MediaProjection et de la restauration de l'historique.

## Suite
Poursuivre les lots 2533–2552 sur un autre sous-ensemble du chantier de fiabilité, puis lancer la validation complète uniquement après clôture des groupes.
