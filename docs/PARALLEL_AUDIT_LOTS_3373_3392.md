# Groupe 3373–3392 — lisibilité et désambiguïsation des archives cloud

Date : 16/12/2026
Branche : `android/rebuild-from-main`
Nature : audit ciblé et spécification fonctionnelle à partir des lots 411–415 de `docs/CLOUD_BACKUP_AUDIT.md` et du registre maître issue #5. Aucun code applicatif modifié.

## Constat confirmé dans l'audit de référence

Le listing cloud :
- est limité au préfixe du compte connecté ;
- est trié par date de création décroissante ;
- affiche actuellement date, nom technique et taille ;
- laisse l'utilisateur choisir explicitement une archive puis confirmer le remplacement des données de la tablette ;
- ne propose pas de suppression d'archive cloud et ne modifie pas le téléphone source.

L'audit du lot 411 relève une limite d'ergonomie précise : la liste ne présente ni l'appareil source, ni le profil actif, ni le nombre de profils/images. Deux sauvegardes proches peuvent donc être difficiles à distinguer. Le lot 415 a déjà durci la taille des archives : métadonnée entière positive et plafonnée à 160 Mio, les valeurs absentes, fractionnaires, invalides ou hors plage étant rejetées.

## Décision pour ce groupe

Ne pas modifier le format ZIP ni les écrans sans inspection des modèles et du code exacts. La prochaine implémentation devra enrichir le manifeste versionné avec des métadonnées descriptives non sensibles, puis afficher un résumé dans la liste cloud.

## Spécification d'acceptation proposée

1. **Métadonnées exportées** : version du manifeste, date UTC de création, libellé générique de l'appareil source (sans identifiant matériel), identifiant du profil actif déjà présent dans l'archive, nombre de profils et nombre d'images référencées.
2. **Confidentialité** : aucun jeton, email, UUID de compte, identifiant Android/IMEI, chemin local, nom de fichier privé ou secret dans le manifeste descriptif.
3. **Compatibilité** : les anciennes archives sans ces champs restent restaurables ; les champs descriptifs absents affichent « information indisponible » et ne bloquent pas une restauration valide.
4. **Validation** : bornes strictes des chaînes et compteurs, types exacts, rejet des valeurs incohérentes, aucun parsing non borné.
5. **Interface** : chaque entrée présente date, appareil, profil actif, nombre de profils et images ; le nom technique/hash reste consultable en détail, mais n'est plus le seul moyen de différencier deux archives.
6. **Choix sûr** : avant restauration, récapitulatif clair de l'archive choisie et rappel que les catégories couvertes de la tablette seront remplacées ; aucune fusion implicite.
7. **Non-régression** : tests anciens manifestes, nouveaux manifestes, champs absents/mal typés, compteurs excessifs, profil actif absent, affichage de plusieurs archives proches et cohérence entre résumé affiché et contenu réellement restauré.
8. **Données** : aucune suppression d'archive, aucune modification du téléphone source, aucune modification de données Supabase pendant cette évolution.

## Dépendances et limites

- Le transfert des captures en attente OCR/quarantaine reste un chantier distinct et non implémenté (groupe 3353–3372).
- Les essais réels cloud, téléphone→tablette, arrêt forcé, stockage faible et conflits multi-appareils restent à réaliser.
- Les tests existants restent non exécutés jusqu'à la campagne finale demandée.
- Avant codage, localiser le modèle de manifeste, le parseur, le modèle de liste et le composant UI exacts sur la branche cible ; comparer les équivalents des branches historiques selon la règle du registre maître.

## Validation et protection

- Audit documentaire ciblé ; aucun code applicatif modifié.
- Aucun test, build, compilation, lint, APK ou workflow Actions lancé.
- Aucune archive, capture, donnée de profil, compte, session, jeton ou donnée Supabase modifié ou supprimé.
- `main` et les branches historiques restent intactes.
