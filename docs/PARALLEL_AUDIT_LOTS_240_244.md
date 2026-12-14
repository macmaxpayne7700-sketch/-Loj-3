# Lots 240 à 244 — Coach tactique Cage et Tumulte

Branche : `android/rebuild-from-main`
HEAD de départ : `a76d2857fa5260198e11630a6c747454441a8e10`
Fichiers : `AdviceScreen.kt`, `GameModels.kt`, `GeminiAssistantRepository.kt`, `LandsOfJailApp.kt`.
Audit statique uniquement ; aucun appel au backend, aucun test/build/Actions/APK exécuté.

## Lot 240 — données réellement transmises au Coach
**ÉTAT : ENTRÉES PROFIL TRANSMISES AU BACKEND ; RÉSULTAT NON VALIDÉ.**

Le câblage Android transmet à `fetchTacticalAdvice` :
- mode, langue et rôle du joueur ;
- liste de héros du profil, avec leurs champs/compétences ;
- liste de robots ;
- puissance ;
- position dans l'événement ;
- capacité de marche ;
- nom du gorille si le mode le demande.

Le client envoie ces données à `/api/advice`. Le code source consulté ne contient pas l'implémentation distante du moteur qui calcule le classement final. La personnalisation par héros possédés ne peut donc pas être déclarée validée uniquement depuis le client.

## Lot 241 — Cage : chef, participant et solo
**ÉTAT : SÉPARATION UI ET CONSIGNES PRÉSENTES ; VALIDATION DES COMPÉTENCES À FAIRE.**

L'écran propose les positions `leader`, `joiner` et `solo`. Le texte métier du mode Cage distingue :
- chef : trois héros et leurs compétences de guerre ;
- participant : premier héros et compétence appliquée sous Rally Bonus ;
- éviter les bonus dupliqués ;
- ratios affichés comme candidats et à confirmer par rapports.

**À FAIRE :** vérifier que le moteur distant classe les héros possédés, contrôle le niveau et le nom canonique de chaque compétence de guerre, puis sélectionne trois héros distincts pour le chef et un seul premier héros pour le participant. Une simple présence d'un mot « War » ou d'un niveau renseigné ne suffit pas. ADA doit rester conditionnelle à sa compétence exacte et son niveau réellement possédé.

## Lot 242 — Tumulte : garnison, renfort et tourelles
**ÉTAT : TROIS RÔLES SÉPARÉS ; LES DEUX TOURELLES NE SONT PAS DISTINGUÉES DANS L'UI.**

L'UI propose `garrison`, `reinforcement` et `turret`. Le modèle décrit la défense personnelle, le renfort allié et les deux tourelles ; il déconseille un ratio universel.

**À FAIRE :** séparer tourelle 1 et tourelle 2 si leurs rôles ou données diffèrent, puis adapter la recommandation au rôle exact, à la capacité et aux troupes disponibles. Ajouter les vagues/horaires seulement s'ils sont confirmés par des sources de jeu à jour. Pas de ratio universel inventé.

## Lot 243 — mode de secours sans backend
**ÉTAT : GARDE-FOU PRÉSENT, PAS DE CLASSEMENT AUTOMATIQUE.**

Si le backend échoue, `fetchDirectInternetGuides()` recherche des guides en ligne. Le mode de secours :
- ne compare pas les niveaux et compétences du roster ;
- ne calcule aucun classement personnalisé des meilleurs héros ;
- ne calcule aucun ratio optimal ;
- présente les héros du profil comme non classés et marque les recommandations comme incertaines.

**À CONSERVER :** cette distinction entre guide consulté et conseil personnalisé. Ne jamais présenter le fallback comme un résultat tactique calculé.

## Lot 244 — boucle d'apprentissage par rapports
**ÉTAT : DONNÉES DE COMBAT INSUFFISANTES POUR OPTIMISER.**

Le journal Gorilla conserve dégâts, ratio, héros, robot, bonus et date ; les moyennes sont séparées par gorille/bonus/ratio et exigent plusieurs essais. Aucun équivalent structuré complet n'a été identifié dans l'écran de conseils pour les rapports Cage/Tumulte.

**À FAIRE :** créer une saisie structurée et facultative des rapports de combat : mode, rôle, héros et compétences actifs, ratio réel, capacité, bonus, résultat/dégâts et date. Anonymiser tout identifiant personnel. Comparer uniquement des essais comparables ; afficher les intervalles/incertitudes et demander plusieurs observations avant de promouvoir un ratio candidat en recommandation.

## Prochaine vague
- 245–249 : catalogue progression, coûts et couverture bâtiment/recherche.
- 250–254 : ressources, icônes et objectifs automatiques.
- 255–259 : Coach de dépenses et objectifs personnalisés à partir des stocks confirmés.

Aucun rapport de combat utilisateur utilisé, aucune donnée joueur modifiée, aucun backend appelé. `main` intacte. Lots K et N réservés à la phase finale.
