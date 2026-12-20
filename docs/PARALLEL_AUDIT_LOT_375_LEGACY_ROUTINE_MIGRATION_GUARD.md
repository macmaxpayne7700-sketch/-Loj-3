# Lot 375 — Migration stricte des anciennes routines

## Défaut corrigé

L'ancien chemin de migration convertissait directement les durées avec `Number.toInt()`, les échéances avec `Number.toLong()`, puis bornait silencieusement les minutes avec `coerceIn(1, 10080)`. La saisie de durée était également nettoyée en supprimant les caractères non numériques et en tronquant la valeur.

Ces conversions pouvaient transformer une donnée historique invalide en une autre valeur sans conserver une copie exploitable de l'ensemble de la migration.

## Changement

- Les minutes historiques doivent être des nombres entiers exacts compris entre 1 et 10 080.
- Les échéances et temps de pause doivent être des nombres entiers exacts positifs ou nuls.
- Les booléens doivent réellement être des booléens.
- Les champs de saisie doivent être des chaînes numériques de cinq caractères maximum et, lorsqu'elles ne sont pas vides, représenter une durée de 1 à 10 080 minutes.
- Toute valeur invalide provoque la mise en quarantaine de la migration entière : les routines par défaut sont utilisées, sans conversion approximative.
- La sauvegarde de quarantaine conserve le type et la représentation textuelle des valeurs de `offline_routine`, ainsi que la valeur et le type de `legacy_routine_preferences_v1`.
- La clé de quarantaine est en écriture initiale uniquement : une copie de récupération existante n'est jamais remplacée.
- Les préférences historiques ne sont pas supprimées.

## Tests ajoutés

- Valeurs fractionnaires, hors plage, négatives et durée textuelle mal formée : quarantaine, valeurs par défaut et sources historiques intactes.
- Valeurs historiques exactes valides : migration conservée sans altération.

## Limites de validation

Les tests ont été ajoutés mais ne sont pas exécutés dans ce lot. Aucun build Gradle, lint, workflow GitHub Actions, APK ou changement Supabase n'a été lancé.
