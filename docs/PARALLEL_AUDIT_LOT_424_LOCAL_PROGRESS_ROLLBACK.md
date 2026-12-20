# Lot 424 — retour arrière des préférences Coach/SvS après import ZIP

## Défaut constaté
Le rollback reconstruisait les préférences Coach/SvS via le sérialiseur de sauvegarde. Deux cas restaient fragiles :
- une valeur locale préexistante mal typée pouvait échouer à la validation stricte et empêcher son retour exact ;
- une clé de progression introduite par l'archive en échec, absente du snapshot initial, pouvait ne pas être supprimée par le rollback.

## Correction
- Nouveau helper `restoreLocalProgressPreferenceSnapshot`.
- Il calcule l'union des clés de progression initiales et présentes après la tentative d'import.
- Il efface ces clés dans l'éditeur de rollback, puis restaure les valeurs initiales depuis le snapshot SharedPreferences sans conversion de type.
- Les clés Coach nouvellement introduites par l'import raté sont ainsi supprimées ; les anciennes valeurs sont rétablies, y compris si elles sont mal typées mais restaurables par SharedPreferences.

## Régression ajoutée
Le test simule un import ayant remplacé une ancienne valeur `goal_power` de type Int par une String, modifié un marqueur SvS et introduit une nouvelle clé Coach. Il vérifie le retour à l'Int initial, au marqueur SvS initial et la suppression de la nouvelle clé Coach.

## Limites de validation
Test écrit mais non exécuté. Le scénario utilise le helper de rollback directement ; une panne forcée du commit de l'archive et du rollback reste à tester dans le lot K et sur appareil. Aucun build, lint, workflow Actions ou APK lancé. Aucune donnée utilisateur, cloud ou Supabase modifiée.
