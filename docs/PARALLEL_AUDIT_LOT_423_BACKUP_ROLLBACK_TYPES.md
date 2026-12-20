# Lot 423 — retour arrière de restauration ZIP et types de préférences

## Défaut constaté
Le chemin de rollback de l'import ZIP capturait plusieurs clés de SharedPreferences avec `as? String`. Si une clé préexistante était mal typée (par exemple un Int ou un Long au lieu d'une String), le rollback la traitait comme absente et la supprimait. Cela pouvait détruire une valeur locale préexistante précisément lors d'un import qui échoue.

## Correction
- Le snapshot complet `prefs.all.toMap()` reste la source de vérité.
- Le rollback restaure maintenant les valeurs originales de `player_profiles_v1`, `active_profile_id`, `gorilla_damage_log_v1`, des préférences legacy de compte/routine, de `routine_items_v1` et de `restored_cloud_alliance_id` avec `restorePreferenceValue`.
- Les types String, Boolean, Int, Long, Float et StringSet sont restaurés sans coercition. Une valeur d'un type non pris en charge provoque un échec fermé plutôt qu'une suppression silencieuse.
- Les clés conditionnelles restent restaurées uniquement lorsque l'import avait tenté de les remplacer.

## Régression ajoutée
Test de restauration des types originaux Int, Long, Boolean et StringSet pour des clés de profil, routine et identifiant d’alliance mal typées.

## Limites de validation
Le test est écrit mais non exécuté. Il vérifie le mécanisme de restauration typée, pas une panne réelle de `SharedPreferences.Editor.commit()` sur appareil. Aucun build, lint, workflow Actions ou APK lancé. Aucune donnée cloud/Supabase ni donnée utilisateur n'a été modifiée.
