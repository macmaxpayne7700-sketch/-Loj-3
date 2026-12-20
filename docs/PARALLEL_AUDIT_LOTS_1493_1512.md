# Groupe parallèle — lots 1493–1512

Branche : `android/rebuild-from-main`

## Correctif livré

Le contrôle du tableau de bord a révélé que plusieurs intitulés passaient encore en anglais lorsque la langue italienne était sélectionnée. La fonction de traduction avait un fallback anglais par défaut : certains appels ne fournissaient que les six premières langues.

Le correctif complète les traductions italiennes des libellés suivants :
- Vue d'ensemble → Panoramica
- Héros → Eroi
- Robots → Robot
- Ressources → Risorse
- Événements → Eventi
- Codes → Codici
- Idées → Idee
- Alliance → Alleanza
- Paramètres → Impostazioni
- Historique → Cronologia

Les traductions FR, EN, DE, TR, RU et ZH sont conservées. Le fallback anglais reste disponible pour les appels qui n'ont pas encore de traduction dédiée, mais les libellés ci-dessus ne dépendent plus de ce fallback en italien.

## Contrôles statiques du groupe

1. Sélecteur et code de langue IT : conservés.
2. En-tête du Coach : titre toujours calculé depuis le nom d'alliance fourni au profil actif.
3. Mascotte : ressource loup conservée.
4. Bannière : ressource prison conservée.
5. Statistiques du tableau de bord : libellés italiens contrôlés.
6. Accès rapides : dix intitulés complétés en italien.
7. Descriptions des raccourcis : textes italiens présents dans le fichier contrôlé.
8. Réglages de capture : libellés d'état IT présents.
9. Autorisations : libellés IT présents.
10. Détection du jeu : libellés IT présents.
11. Import d'images : libellé IT présent.
12. Analyse d'écran : libellé IT présent.
13. Titre du panneau : traduction IT déjà présente.
14. Colonne téléphone : seuil de disposition existant conservé.
15. Grille tablette : seuil de disposition existant conservé.
16. Accessibilité du bouton de réglages : description d'état conservée.
17. Textes de bienvenue : traduction IT présente.
18. Résumé de puissance : traduction IT présente.
19. Rôles du joueur : traductions IT présentes.
20. Aucun nom d'alliance par défaut n'est introduit par ce correctif.

## Validation différée

- Vérification statique des sources ciblées uniquement.
- Tests unitaires, compilation, Lint, APK et GitHub Actions : **non exécutés**, conformément à la consigne de validation globale à la fin des groupes.
- Aucun profil, compte, sauvegarde, capture, secret ou donnée Supabase modifié.
- La branche `main` n'est pas ciblée par ces commits.

## Suite

Poursuivre les lots 1513–1532, en conservant les sept langues et les choix visuels déjà approuvés.
