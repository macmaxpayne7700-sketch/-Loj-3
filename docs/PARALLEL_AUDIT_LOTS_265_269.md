# Lots 265 à 269 — navigation, profils locaux et changement de compte

Branche : `android/rebuild-from-main`
HEAD de départ : `8c70938ac3ec5f43552dfdd00d03928bf6d00b33`
Fichiers contrôlés : `LandsOfJailApp.kt`, `SettingsScreen.kt`, `SupabaseAccountCard.kt`, `SupabaseAuthRepository.kt`.
Audit statique ; aucun test/build/Actions/APK exécuté.

## Lot 265 — déconnexion : correction et présence réelle
**ÉTAT : FONCTION PRÉSENTE.**

La déconnexion n'est pas directement dessinée dans `SettingsScreenExtracted`, mais cette page affiche `SupabaseAccountCard`. Cette carte :
- présente un bouton « Déconnexion » ;
- demande confirmation ;
- avertit que les données de jeu locales ne seront pas supprimées ;
- appelle `auth.signOut()` ;
- met la session de la carte à null en cas de succès.

Correction déjà consignée dans le rapport lots 230–234 et dans l'issue #5 (commentaire de correction).

## Lot 266 — déconnexion et jetons FCM
**ÉTAT : PROTECTION PRÉSENTE, NETTOYAGE DISTANT BEST-EFFORT.**

`SupabaseAuthRepository.signOut()` :
- prend le mutex FCM puis le mutex de session ;
- tente de retirer le jeton FCM de l'installation pour l'utilisateur courant ;
- tente la révocation distante Supabase ;
- efface localement les jetons de session par `commit()` même si la révocation distante échoue ;
- signale une erreur si l'effacement local durable échoue.

Le retrait distant du jeton FCM est best-effort : si le réseau échoue, l'ancien jeton peut rester enregistré côté serveur jusqu'à nettoyage ultérieur, même si la session locale est effacée.

**À VALIDER :** déconnexion hors ligne, jeton FCM inaccessible, reconnexion avec un autre compte sur la même installation, réception d'une notification destinée à l'ancien compte. Aucune suppression de profil joueur local ne doit accompagner la déconnexion.

## Lot 267 — changement de profil joueur
**ÉTAT : PARCOURS PRÉSENT ET PROTÉGÉ.**

`switchGameProfile()` :
- refuse le changement si analyse, file d'analyse, capture, revue ou partage est en cours ;
- invalide les autosaves en attente ;
- sauvegarde le snapshot du profil actif ;
- charge les champs du profil cible (langue, rôle, héros, robots, ressources, puissance, progression Forticlad, Gorilla, historique, SvS, objectifs et Alliance) ;
- remet l'écran sur le tableau de bord et efface le résultat de conseil précédent.

**À VALIDER :** tests avec deux profils et des états très différents, captures en attente, échec de sauvegarde et redémarrage après changement. Les routines/minuteries globales sont traitées séparément dans les lots 225–229.

## Lot 268 — identité compte cloud vs profil de jeu
**ÉTAT : DEUX IDENTITÉS SÉPARÉES DANS LE MODÈLE.**

Les profils joueurs locaux sont stockés dans `player_profiles_v1` et le compte cloud authentifié est géré séparément par `SupabaseAuthRepository`. La restauration d'un profil cloud vérifie son propriétaire et enregistre le profil et son attribution de propriétaire sous le verrou prévu.

**À FAIRE :** matrice de tests :
- changer de profil local sans changer le compte cloud ;
- changer de compte cloud sans changer ni fusionner les profils locaux ;
- restaurer un profil appartenant à un autre compte (refus attendu) ;
- déconnecter puis reconnecter le même compte ;
- vérifier que les identifiants d'alliance et droits UI ne restent pas attachés à l'ancien compte.

## Lot 269 — état UI et navigation après changement
**ÉTAT : RESET PARTIEL PRÉSENT ; VALIDATION DE BOUT EN BOUT MANQUANTE.**

Le changement de profil remet l'onglet sur Dashboard et vide le résultat du Coach. La déconnexion met à jour la session dans la carte de compte. Les écrans Alliance/notifications ont leurs propres états asynchrones (lots 215–219).

**À FAIRE :** vérifier qu'aucune donnée d'un ancien profil/compte ne reste visible dans Alliance, Coach, notifications, sauvegarde cloud, Codes ou Idées après bascule. Les actions réseau en cours doivent être associées à leur identité d'origine et ne pas repeupler le nouvel espace.

## Prochaine vague
- 270–274 : synthèse des blocages P0 et matrice de validation du transfert.
- 275–279 : FCM, notifications et changement de compte ; tests de course.
- 280–284 : préparer les corrections applicatives les plus sûres avant la phase finale K/N.

Aucun profil/compte/jeton supprimé, aucune donnée Supabase modifiée, aucun test/build/Actions/APK. `main` intacte.
