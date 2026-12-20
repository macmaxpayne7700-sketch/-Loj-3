# Lot 428 — distinguer envoi terminé et actualisation cloud échouée

## Défaut constaté

Après le dernier profil envoyé, l'interface appelait `fetchGameAccountProfiles()` pour rafraîchir la liste. Si cet appel échouait, le message disait que l'envoi était interrompu et indiquait un envoi partiel, alors que tous les profils avaient déjà été écrits avec succès.

## Correction

- Ajout d'un état local `allProfilesUploaded`, activé seulement après la réussite de chaque écriture du lot.
- Si l'actualisation de la liste échoue après ce point, l'interface indique que tous les profils ont été envoyés et que seule la liste cloud doit être actualisée.
- Si une écriture de profil échoue avant la fin, le message de transfert partiel conserve le nombre exact envoyé et le total provenant de l'instantané durable (lot 427).
- Les textes sont localisés dans les sept variantes déjà utilisées par ce composant.
- Aucun changement dans le protocole cloud, les identifiants, les données locales ou la stratégie de reprise.

## Vérification

Relecture statique des transitions : le marqueur passe à vrai uniquement après la boucle complète d'écritures et avant la lecture de la liste cloud. Le message partiel et le message de rafraîchissement sont séparés.

Aucun test UI/Compose exécuté ; aucun build, lint, test global, workflow Actions ou APK lancé. Aucune donnée cloud ou locale modifiée.

Commit code : `ba091c680fee5532e0bb2cce28912a282812a2c7`.

**Statut : correction intégrée, validation d'exécution restante.**
