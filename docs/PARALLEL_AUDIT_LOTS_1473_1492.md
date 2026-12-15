# Audit parallèle — lots 1473–1492

## Réalisation
- Amélioration de l'accessibilité du bouton de réglages de capture du tableau de bord.
- Le bouton conserve sa cible tactile de 48 dp et son action d'ouverture/fermeture.
- Ajout d'une description d'état dynamique annoncée par les lecteurs d'écran : réglages affichés/masqués.
- Les libellés d'état sont disponibles dans les six langues déjà prises en charge (FR, EN, DE, TR, RU, ZH).
- Aucun changement des permissions, de la détection du jeu, des données de profil, des actions ou de la présentation générale.

## Contrôles et limites
- Modification source enregistrée sur `android/rebuild-from-main`.
- Tests automatisés, compilation, lint et APK non exécutés conformément à la consigne de différer la validation globale jusqu'à la fin des lots.
- Aucun workflow GitHub Actions déclenché.
- La branche `main` reste inchangée.

## Suite
Poursuivre les lots suivants, puis effectuer la validation globale avant de produire l'APK de contrôle.
