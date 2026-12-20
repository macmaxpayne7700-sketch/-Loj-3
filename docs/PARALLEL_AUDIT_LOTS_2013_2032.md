# Lots 2013–2032 — sécurité après écriture distante réussie

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Travail réalisé

### 1. Audit de l'écriture Supabase
Le chemin `syncGameAccountProfile()` a été relu. Il :
- vérifie l'identité de session avant l'écriture ;
- crée sans écraser si le profil n'existe pas ;
- met à jour une ligne existante par compare-and-swap sur `updated_at` ;
- exige exactement une ligne modifiée, sinon remonte un conflit ;
- revérifie l'identité de compte après l'écriture.

### 2. Correction du traitement post-CAS
Dans `CloudProfileAutoSyncWorker.kt`, le cas où l'écriture distante a réussi mais où le commit local du statut `SYNCED` échoue ne renvoie plus `Result.failure()` avec une promesse implicite de réconciliation par retry.

Raison : un retry aveugle du même snapshot n'est pas sûr avec le protocole actuel. La prochaine tentative relirait la révision distante la plus récente, puis pourrait faire un CAS valide qui remplacerait une modification concurrente arrivée après le premier envoi. Le Worker termine donc sans rejouer ce payload. Le statut local peut rester `SYNCING` jusqu'à une actualisation ultérieure ; ce cas nécessite une vraie réconciliation par empreinte/révision, pas un retry automatique du snapshot périmé.

### 3. Test ajouté
`CloudProfileAutoSyncWorkerWiringTest.kt` vérifie la branche post-CAS et protège contre une régression vers un retry aveugle.

## Limites conservées
- Le profil actif reste synchronisé par l'autosave Compose et exclu du Worker.
- La reprise persistante du profil actif après fermeture forcée n'est pas résolue.
- Le statut local peut rester `SYNCING` si SharedPreferences refuse le commit après le succès distant.
- Aucun changement de schéma Supabase ni aucune donnée distante n'a été modifié.
- Aucun profil, capture, session ou sauvegarde locale n'a été supprimé ou remplacé.

## Validation
- Test ajouté mais non exécuté.
- Aucun test global, build, lint, GitHub Actions ou APK lancé conformément à la séquence convenue.
- Branche `main` laissée intacte.
