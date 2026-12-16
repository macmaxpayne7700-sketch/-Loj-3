# Audit de propriété des profils — lots 2993–3012

Branche : `android/rebuild-from-main`

## Défaut corrigé

La lecture du registre local de propriété vérifiait que les marqueurs de compte commençaient par `account:`, mais ne validait pas immédiatement l'identifiant UUID qui suivait. Un marqueur mal formé pouvait donc être chargé dans un registre présenté comme sain, alors que `ownerOf` le considérait ensuite comme invalide. Les opérations de synchronisation restaient bloquées, mais le registre n'était pas déclaré corrompu au point d'entrée et les écritures ultérieures échouaient seulement lors de la validation.

## Correction

Après lecture, le registre est maintenant vérifié avec la même résolution de propriétaire que celle utilisée par les règles de synchronisation. Tout identifiant de profil ou marqueur dont le propriétaire résolu est `Invalid` fait échouer la lecture et renvoie le registre en état `corrupt`. Cela maintient un comportement fail-closed cohérent et évite de continuer à traiter un registre partiellement mal formé comme sain.

## Couverture ajoutée

Le test couvre les marqueurs `account:not-a-uuid`, `account:` et un UUID suivi d'un espace. Dans chaque cas, la lecture doit déclarer le registre corrompu, la synchronisation doit rester interdite et l'enregistrement d'un nouveau profil invité doit échouer sans réécrire le registre.

Test ajouté, non exécuté. Aucun compte, profil, session ou donnée Supabase n'a été modifié.
