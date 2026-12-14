# Lots 245 à 249 — Coach de progression : couverture et provenance

Branche : `android/rebuild-from-main`
HEAD de départ : `095809b1eb447d42396dbc620c6433aad19ddf1c`
Fichiers : `ProgressionCatalog.kt`, `ProgressionCatalogTest.kt`, `ProgressionCoach.kt`, `ProgressionCoachScreen.kt`.
Audit statique ; tests non exécutés.

## Lot 245 — couverture du catalogue
**ÉTAT : CATALOGUE PARTIEL, LIMITES EXPLICITES.**

Catalogues repérés :
- Laboratoire : niveaux 2 à 30.
- Bureau du directeur : lignes sourcées présentes.
- Porte : niveaux 2 à 7.
- Cuisine, Cellule, Usine, Salle utilitaire, Salle de garde : niveaux exacts précoces jusqu'à 6.
- Inventaire : niveaux 2 à 7.
- Buanderie : niveaux 2 à 7.
- Terrain de jeu : niveaux 2 à 6.
- Salle de douche : niveaux 2 à 10.

Les tests du catalogue vérifient ces plages partielles. Les niveaux supérieurs dont les coûts sont abrégés en K/M sur les sources sont volontairement exclus.

**À FAIRE :** inventaire exhaustif du jeu (bâtiments, recherches, niveaux, paliers et prérequis), puis afficher pour chaque catégorie la plage réellement couverte et la plage manquante. Ne pas traiter une absence de ligne comme un coût nul.

## Lot 246 — provenance et date des coûts
**ÉTAT : SOURCES ET DATES PRÉSENTES ; VALEURS COMMUNAUTAIRES NON CONFIRMÉES EN JEU.**

Chaque enregistrement contient sourceLabel, sourceUrl, checkedOn ; la date actuelle de vérification du catalogue est `2026-11-25`. Les coûts sont majoritairement marqués `COMMUNITY_REFERENCE), et les tests interdisent de les présenter comme `VERIFIED_IN_GAME`.

**À FAIRE :** ajouter une provenance par ligne/ressource si les sources divergent, conserver date et version du jeu, et prévoir un statut « à confirmer en jeu ». Les valeurs arrondies doivent rester inconnues tant qu'une mesure exacte n'existe pas.

## Lot 247 — prérequis et dépendances
**ÉTAT : NOTES DE PRÉREQUIS PRÉSENTES ; DÉPENDANCES CALCULABLES NON UNIFORMES.**

Plusieurs lignes contiennent `prerequisiteNotes` affichées à l'utilisateur, alors que `step.prerequisites` reste vide. Le moteur ne peut donc pas ordonner ces prérequis comme des dépendances formelles.

**À FAIRE :** convertir uniquement les prérequis confirmés en identifiants de steps ; garder les conditions textuelles non modélisées comme avertissements. Vérifier les dépendances croisées et cycles avant de calculer un plan complet.

## Lot 248 — calcul prudent des coûts et stocks
**ÉTAT : GARDE-FOUS PRÉSENTS.**

`ProgressionCoach.calculate()` :
- n'utilise que les stocks confirmés les plus récents ;
- exclut les coûts `NEEDS_CONFIRMATION` des totaux ;
- normalise les identifiants de ressources ;
- sature les additions à `Long.MAX_VALUE` ;
- conserve les steps inconnus, prérequis absents, dépendances bloquées et cycles ;
- ne calcule la durée totale que si toutes les étapes sont complètes et ordonnées.

Les tests vérifient des plages précises, les sources et l'exclusion des valeurs arrondies.

**À VALIDER :** exécuter les tests et comparer les coûts dans le jeu sur des comptes de test avant d'élever la confiance.

## Lot 249 — expérience utilisateur et objectifs
**ÉTAT : CALCULATEUR PAR OBJECTIF PRIMAIRE ; COUVERTURE AUTOMATIQUE LIMITÉE.**

Le Coach sélectionne un objectif bâtiment principal ; en cas de plusieurs objectifs non départagés, il demande une sélection plutôt que choisir arbitrairement. Il indique le niveau courant inconnu et la limite de couverture de chaque catalogue. Les stocks OCR incertains ne remplacent pas les quantités confirmées.

**À FAIRE :** élargir les objectifs automatiques à toutes les catégories et recherches après validation du catalogue ; expliquer clairement coût connu, coût inconnu, prérequis textuel, stock confirmé et estimation. Ne pas générer d'ordre de dépense automatique sur un coût non sourcé.

## Prochaine vague
- 250–254 : inventaire ressources, icônes, SvS et objectifs de profil.
- 255–259 : recommandations de dépenses/économies basées uniquement sur stocks confirmés.
- 260–264 : tests unitaires/instrumentés de transfert, à réserver à la phase de validation finale.

Aucune donnée joueur modifiée, aucun coût inventé, aucun test/build/Actions/APK. `main` intacte. Lots K et N réservés à la fin.
