# Lot 422 — confirmation explicite des fiches robots

## Défaut constaté
Le formulaire d'ajout manuel initialisait la case « J’ai vérifié toutes les données » à cochée. Un nouvel enregistrement pouvait donc être marqué fiable sans action explicite de l'utilisateur.

## Correction
- À l'ouverture d'un nouvel ajout, la confirmation est désormais décochée.
- À l'ouverture d'une fiche existante, elle reste cochée uniquement si le robot et toutes ses compétences sont déjà non incertains.
- `applyManualRobotEdit` conserve un état incertain tant que `confirmAllData` est faux, y compris pour un nouvel enregistrement.
- Une raison explicite est conservée/ajoutée lorsque les données n'ont pas été entièrement vérifiées.
- La confirmation explicite continue de lever l'incertitude du robot et de ses compétences.

## Régressions ajoutées
- Ajout manuel sans confirmation : le robot reste incertain.
- Confirmation explicite d'une fiche OCR : l'incertitude du robot et des compétences est levée.

## Limites de validation
Les tests sont ajoutés mais non exécutés. Aucun build, lint, workflow GitHub Actions ni APK n'a été lancé. Aucune donnée utilisateur, sauvegarde cloud ou base Supabase n'a été modifiée.
