# Groupe de lots 2373–2392 — finition visuelle du tableau de bord

Date : 16/12/2026  
Branche : android/rebuild-from-main  
Domaine : tableau de bord / bannière prison / thème saisonnier.

## Travail réalisé

- Ajout d'un liseré supérieur fin (3 dp) à la bannière prison du tableau de bord.
- Le liseré utilise un dégradé horizontal construit à partir des couleurs primary et tertiary du thème actif ; il suit donc la saison sélectionnée par la palette existante sans coder une couleur saisonnière en dur dans l'écran.
- L'illustration de prison, le titre localisé dans les sept langues et le voile sombre qui assure la lisibilité du titre sont conservés.
- Le liseré reste décoratif et n'ajoute aucun élément à l'arbre d'accessibilité.

## Fichier modifié

- android/app/src/main/java/com/landsofjail/assistant/ui/DashboardScreen.kt

## Contrôles et limites

- Le mapping des quatre saisons et la cohérence entre accent du tableau de bord et icône saisonnière sont déjà couverts par SeasonalThemeTest ; aucun changement à ces règles.
- Pas de test, build, lint, workflow Actions ni APK exécuté ou généré.
- Contrôle visuel sur téléphone/tablette et vérification des quatre palettes restent à faire lors de la validation finale sur appareil.
- Aucun profil, capture, compte ni donnée Supabase modifié.

## Suivi

- Groupe 2373–2392 : liseré saisonnier ajouté ; validation appareil en attente.
- main reste inchangée.
