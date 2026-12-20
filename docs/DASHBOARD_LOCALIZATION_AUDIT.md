# Audit de localisation du tableau de bord — lots 2933–2952

Branche : `android/rebuild-from-main`

## Contrat des sept langues

Le tableau de bord utilise `dashboardText` pour sélectionner les libellés FR, EN, DE, TR, RU, ZH et IT. Son paramètre italien avait une valeur par défaut égale à l'anglais. Cette valeur de secours pouvait masquer un nouvel appel incomplet : l'écran aurait semblé fonctionner, mais certains libellés seraient restés en anglais en italien.

Le paramètre italien est maintenant obligatoire et la fonction est accessible aux tests du module. Les 48 appels relevés dans `DashboardScreen.kt` fournissent explicitement leurs huit arguments (langue + sept traductions). Un test de non-régression vérifie que la sélection IT renvoie bien la chaîne italienne fournie, distincte de l'anglais.

## Validation

Test ajouté, non exécuté. Aucun build, compilation, lint, GitHub Actions ou APK lancé. Aucun profil, compte, capture, session ou donnée Supabase modifié. `main` inchangée.
