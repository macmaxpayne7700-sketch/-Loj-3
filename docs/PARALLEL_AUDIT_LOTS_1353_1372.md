# Audit parallèle — lots 1353–1372

## Réalisations

- Le titre de la section « Capture & Détection prêtes » / « Required Setup » reçoit maintenant la sémantique d'en-tête Compose. Les lecteurs d'écran peuvent mieux repérer cette section, comme ils le font déjà pour le titre du Coach, « Vue d'ensemble » et « Accès rapide ».
- Le bouton d'ouverture des réglages de capture passe de 32 dp à 48 dp. Cette cible tactile plus confortable facilite l'activation sur téléphone.
- L'action existante du bouton, son icône et ses libellés localisés dans les six langues sont conservés.
- Le titre du Coach reste calculé à partir du nom d'alliance du profil actif ; aucun nom d'alliance n'est codé en dur.
- Le loup, le bandeau prison avec grilles et miradors, les couleurs saisonnières et la disposition responsive ne sont pas modifiés.

## Contrôles

- Vérification de la présence des deux changements dans `DashboardScreen.kt` effectuée après commit.
- Aucun test automatisé, build, APK, Lint ou workflow GitHub Actions n'a été lancé, conformément à la consigne de regrouper la validation globale à la fin.
- La branche `main` n'est pas modifiée.

## Commit

- Code : `3ca2615d0f8d53a989f8808b9c13f3704844c187`
