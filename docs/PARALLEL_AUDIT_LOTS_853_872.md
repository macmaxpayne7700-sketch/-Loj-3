# Audit parallèle — lots 853 à 872

Branche : `android/rebuild-from-main`
Base contrôlée : `99bb8548005d23eb4e439045d3ba1c2036df52ed`
Commit de cette série : `b76bde62d688eb921d61800f788dceb2dbd73e0c`

## Lots 853–858 — contenu réel de la sauvegarde joueur

Inspection de `SavedPlayerProfile`, `CloudGameAccountProfilePayload` et du constructeur `snapshotProfile`.

Le profil joueur sérialisé contient déjà :
- héros et robots ;
- ressources et puissance actuelle ;
- analyses/captures structurées ;
- niveau Forticlad/QG, bâtiments et laboratoire ;
- données d'événements, objectifs, espace alliance et préparation SvS.

L'enveloppe Cloud versionnée associe ce profil à la progression Coach du même identifiant. Les anciennes lignes qui ne contiennent que le profil joueur restent lisibles ; l'absence de progression n'est pas remplacée par une progression inventée.

Conclusion : la sauvegarde Cloud complète est le canal de transfert pour ces catégories. Pas besoin d'un envoi distinct qui risquerait de désynchroniser héros, robots, puissance, QG et ressources.

## Lots 859–866 — protection des modifications multi-appareils

Défaut confirmé : `syncGameAccountProfile` faisait auparavant un upsert avec `resolution=merge-duplicates`. Deux appareils pouvaient donc remplacer silencieusement la même sauvegarde.

Correction appliquée dans `SupabaseAuthRepository.kt` :
- lecture de la révision Cloud avant écriture ;
- si le profil n'existe pas, insertion avec `resolution=ignore-duplicates` : une création concurrente ne devient pas un écrasement ;
- si le profil existe, mise à jour conditionnelle filtrée par compte, identifiant du profil et valeur exacte de `updated_at` lue ;
- vérification qu'une seule ligne a été créée/mise à jour ;
- zéro ligne modifiée = conflit explicite demandant de recharger la version Cloud ;
- vérification que le compte connecté n'a pas changé pendant l'opération.

Cette protection est un compare-and-swap côté API REST ; elle ne fusionne pas automatiquement deux versions et ne supprime aucune sauvegarde.

## Lots 867–872 — séparation compte / profil / développeur

Audit du code :
- le compte Supabase identifie le propriétaire des sauvegardes ;
- chaque profil joueur conserve son propre identifiant stable ;
- les données du joueur sont dans `game_account_profiles` et son enveloppe versionnée ;
- `player_profiles` est une ancienne fiche publique d'alliance, utilisée par `syncPlayerProfile` pour pseudo, puissance, résumé héros/robots ; ce n'est pas le stockage complet de sauvegarde ;
- `is_app_developer` est un RPC distinct du rang d'alliance. Aucun rang R1–R5 ne doit accorder les droits développeur.

Le flux de restauration groupée ajouté dans les lots précédents reste add-only : les profils locaux existants ne sont pas remplacés automatiquement.

## Limites et validation

- Modification de code effectuée : protection contre l'écrasement concurrent dans la synchronisation d'un profil Cloud.
- Inspection statique effectuée : champs inclus dans le profil complet et distinction entre sauvegarde privée et fiche publique d'alliance.
- Aucun test exécuté, aucun build, aucun Lint, aucune Action GitHub et aucun APK, conformément à la consigne de réserver la validation globale à la fin.
- Aucune modification du schéma, des politiques RLS ou des données distantes Supabase.
- La récupération automatique des profils à la connexion et l'affichage complet du statut développeur restent à valider dans le flux global.
- La gestion interactive d'un conflit (comparaison des deux versions et choix explicite) reste à construire ; pour l'instant, l'écriture conflictuelle est bloquée et signalée.

`main` n'a pas été modifiée.
