# Audit parallèle — lots 1453 à 1472

## Réalisations

- Extraction de la construction du libellé d'accessibilité des cartes « Accès rapide » dans une fonction dédiée, réutilisée par le tableau de bord.
- Le libellé combine le titre et la description en une annonce unique, avec nettoyage des espaces superflus.
- Les cas où le titre ou la description est vide sont traités sans ponctuation parasite.
- Ajout de tests unitaires couvrant la combinaison normale, les espaces et les champs absents.
- Les raccourcis conservent leurs actions et leur rôle de bouton. Le titre du Coach reste dynamique selon l'alliance du profil actif ; loup, palette saisonnière et bannière prison restent inchangés.

## Contrôles et limites

- Modifications enregistrées sur `android/rebuild-from-main`.
- Tests ajoutés mais non exécutés ; compilation, Lint et APK non lancés afin de conserver la validation globale pour la fin.
- Aucune GitHub Action déclenchée.
- La branche `main` reste inchangée.
