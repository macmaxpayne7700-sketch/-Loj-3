# Groupe parallèle — lots 1513–1532

Branche : `android/rebuild-from-main`

## Amélioration livrée

Le titre du Coach reste construit à partir du nom d'alliance du profil actif. L'audit a identifié un cas limite : un nom d'alliance saisi avec plusieurs espaces, tabulations ou retours à la ligne pouvait produire un titre irrégulier dans l'en-tête compact du tableau de bord.

Le normalisateur de `dashboardCoachTitle` :
- supprime les espaces en début et fin ;
- remplace toute suite d'espaces, tabulations ou retours à la ligne par un espace simple ;
- conserve le nom d'alliance choisi, sans le remplacer par une alliance codée en dur ;
- affiche simplement « Coach » lorsque le nom est vide ou ne contient que des espaces.

## Couverture de tests ajoutée

Le fichier `DashboardCoachTitleTest.kt` couvre maintenant :
1. plusieurs noms d'alliance (YRo, Wolf, ABC) ;
2. les espaces en début et fin ;
3. les espaces multiples ;
4. les retours à la ligne ;
5. les tabulations ;
6. les noms vides ou composés uniquement d'espaces blancs.

Les tests ont été ajoutés mais **pas exécutés**, conformément à la consigne de différer la validation globale.

## Vérifications complémentaires — 20 points

- titre du Coach issu du profil actif ;
- absence de valeur d'alliance par défaut ;
- nettoyage des espaces extérieurs ;
- réduction des espaces multiples ;
- réduction des tabulations ;
- réduction des retours à la ligne ;
- chaîne vide gérée ;
- chaîne blanche gérée ;
- titre affiché sur une seule ligne ;
- troncature visuelle existante conservée ;
- mascotte loup conservée ;
- bannière prison conservée ;
- icône hiver présente ;
- icône printemps présente ;
- icône été présente ;
- icône automne présente ;
- rafraîchissement de l'icône au démarrage ;
- rafraîchissement au retour au premier plan ;
- palette saisonnière conservée ;
- sept langues conservées, dont l'italien.

## Validation différée

- Vérification statique des fichiers modifiés et des ressources existantes.
- Tests unitaires, compilation, Lint, APK et GitHub Actions : **non exécutés**.
- Aucune donnée utilisateur, profil, sauvegarde ou configuration Supabase modifiée.
- Branche `main` non modifiée.

## Suite

Poursuivre les lots 1533–1552 et conserver les sept langues ainsi que les choix visuels approuvés.
