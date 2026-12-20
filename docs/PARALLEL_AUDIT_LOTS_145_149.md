# Lots 145 à 149 — audit des données Ressources, routines et transfert

Branche : `android/rebuild-from-main`. Audit statique ciblé des écrans, modèles et sérialisation. Aucun test/build/Actions, aucune migration ou modification Supabase.

## Lot 145 — Journal des événements
**ÉTAT : AUDITÉ — PERSISTANCE PAR PROFIL.**
- Le journal enregistre date, score et notes dans `EventProgressRecord`.
- Une entrée de même événement et même date est remplacée (identifiant réutilisé) ; suppression explicite par entrée.
- Le modèle est un champ de `SavedPlayerProfile`, donc inclus dans la sérialisation du profil.
- La date est un champ texte libre : pas de validation/calendrier strict, risque de formats incohérents qui compliquent les comparaisons.
**À FAIRE :** validation date non destructive et tests d'upsert/suppression sur profils multiples.

## Lot 146 — Préparation SvS et objectifs
**ÉTAT : AUDITÉ — TRANSFÉRABLES VIA LE PROFIL.**
- `svsPreparationChecks`, `objectivePower`, `objectiveTroops` et `objectiveResources` sont des champs de `SavedPlayerProfile`.
- Le payload cloud transporte le `SavedPlayerProfile` complet ; l'archive ZIP sérialise aussi la liste des profils. Ces champs suivent donc le profil dans ces parcours.
- Le texte de l'écran indique « sur cet appareil », ce qui est incomplet/mis en contradiction avec la sauvegarde de profil et son transfert cloud/ZIP.
- La checklist est normalisée à la taille courante dans l'UI ; vérifier la compatibilité lors d'ajout futur de cases.
**À FAIRE :** clarifier les libellés selon les destinations de sauvegarde réellement activées et ajouter un test de round-trip ZIP/cloud couvrant les quatre champs.

## Lot 147 — Routines et transfert
**ÉTAT : ÉCART DE PÉRIMÈTRE CONFIRMÉ.**
- Les routines sont stockées dans la préférence locale `loj_assistant` sous `ROUTINE_STATE_KEY`, et non dans `SavedPlayerProfile`.
- L'archive ZIP capture les préférences locales (sauf clés exclues) ; le payload cloud de profil ne contient que `SavedPlayerProfile`. Les routines ne suivent donc pas la sauvegarde cloud de profil.
- Cela confirme la distinction entre archive locale ZIP et sauvegarde cloud des profils.
**À FAIRE :** proposer une sauvegarde cloud séparée des routines ou indiquer explicitement qu'elles nécessitent un ZIP pour migrer de téléphone.

## Lot 148 — Autosauvegarde des routines
**ÉTAT : PROTECTIONS PRÉSENTES, TESTS CIBLÉS À AJOUTER.**
- L'écran refuse l'autosauvegarde si le chargement a échoué, pour ne pas écraser les routines illisibles par des valeurs par défaut.
- Écriture sous `BackupStorageCoordinator.withExclusive`, génération monotone, `commit()` synchrone et vérification de son résultat.
- Après échec de sauvegarde, l'état passe en échec et bloque les écritures ultérieures.
**À FAIRE :** tests déterministes chargement corrompu, échec commit, restauration pendant écriture et changement de génération.

## Lot 149 — Progression Forticlad
**ÉTAT : GARDE-FOUS PARTIELS.**
- Le progrès des sept bâtiments est normalisé avant affichage/calcul : niveau borné 0–10, étapes 0–4, cible cohérente.
- Les recherches du laboratoire ont un modèle séparé (paliers 1/3, listes de quatre et deux recherches, déblocage palier 4).
- Le modèle seul ne garantit pas la normalisation des listes du laboratoire lorsqu'un ZIP ancien ou une donnée cloud mal formée est restauré.
**À FAIRE :** valider longueurs et bornes des recherches à la frontière de restauration et tester les valeurs mal formées sans perte silencieuse de données.

## Synthèse
- Le journal et les objectifs SvS sont dans le profil et suivent le transfert du profil.
- Les routines restent hors du profil : ZIP oui, sauvegarde cloud de profil non.
- Les routines ont déjà des protections d'écriture utiles, mais les scénarios d'échec restent à tester.
- La progression laboratoire mérite une validation stricte à l'import.
Aucun fichier de données utilisateur n'a été lu ou modifié ; aucune donnée, sauvegarde, compte ou secret n'a été supprimé.