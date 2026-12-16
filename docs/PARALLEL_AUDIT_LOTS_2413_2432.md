# Groupe 2413–2432 — fiabilité de l’icône saisonnière

## Périmètre
Durcissement de la sélection de l’icône de lancement saisonnière, sans modifier les illustrations du loup ni les couleurs déjà validées.

## Modifications
- `SeasonalLauncherIcon.enabledAliasesForMonth(month)` expose désormais l’état attendu des alias pour un mois donné.
- La sélection produit un ensemble contenant exactement un alias actif.
- `refresh()` applique un état explicite à chacun des quatre alias (activé pour la saison courante, désactivé pour les autres), au lieu de traiter séparément l’activation et les désactivations.
- Ajout de tests couvrant les douze mois, l’unicité de l’alias actif et le rejet des mois invalides.

## Vérifications du périmètre
- Le manifeste déclare bien quatre alias saisonniers et un seul est configuré actif par défaut (hiver).
- `MainActivity` rafraîchit l’icône à la création et à la reprise de l’application.
- Les alias partagent le même emblème du loup ; seul le fond adaptatif change selon la saison.

## Validation différée
- Tests unitaires ajoutés, non exécutés.
- Aucun build, lint, workflow Actions ou APK lancé.
- Aucune donnée utilisateur, sauvegarde ou donnée Supabase modifiée.
- La vérification visuelle réelle sur lanceur Android reste à effectuer lors de la validation finale.

## État
Groupe documenté sur `android/rebuild-from-main`; `main` n’a pas été modifiée.
