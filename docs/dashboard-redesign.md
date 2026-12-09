# Refonte du tableau de bord joueur

Date : 2026-12-09
Branche de travail : `audit/ameliorations-android`

## Intention

Faire du premier écran une fiche de joueur moderne, visuelle et immédiatement lisible, inspirée de la fiche de profil fournie en référence. Le tableau de bord doit présenter des cartes, des jauges et des raccourcis utiles, pas une succession de paragraphes.

Le tableau de bord reste un résumé : les écrans Héros, Robots, Ressources, Conseils, Alliance et Historique conservent leurs fonctions détaillées.

## Composition cible

1. **Bannière joueur** : avatar ou visuel de profil si disponible, pseudo, serveur, alliance, rang et niveau principal. Chaque donnée absente est affichée comme non renseignée, jamais devinée.
2. **Puissance** : valeur principale bien visible, niveau QG/prison et date de dernière mesure. Une valeur OCR incertaine doit porter un indicateur clair et ne pas être présentée comme confirmée.
3. **Indicateurs rapides** : progression des héros, robots, ressources et bâtiments, avec compteurs et accès directs aux écrans correspondants.
4. **Objectif prioritaire** : une carte principale avec objectif suivant, progression uniquement si le niveau actuel et la cible sont connus, prérequis, stocks confirmés et manquants. Si les coûts ou niveaux ne sont pas documentés, afficher « à confirmer » plutôt qu'une barre fictive.
5. **Prochaine action recommandée** : une action concrète issue des données du profil (ex. compléter un champ héros, capturer le QG, renseigner l'inventaire, préparer une amélioration). Un seul appel à l'action prioritaire, avec accès au bon écran.
6. **Activité récente** : dernière capture, dernière mesure de puissance et événements récents réellement enregistrés.
7. **Dépenses facultatives** : suivi personnel des packs achetés, désactivable et non intrusif. Saisie manuelle du nom du pack, du prix, de la devise et de la date; affichage du total sur une période et du cumul. Ne jamais présenter les achats comme nécessaires à la progression, ni recommander de dépenser.

## État des données constaté

- L'écran Android `DashboardScreen` reçoit déjà puissance, analyses, héros, ressources et robots.
- Le niveau QG/prison, la puissance et le niveau Forticlad peuvent être présents dans `PowerMetric`.
- Les objectifs bâtiment et les manques de profil sont calculés dans le tableau de bord, mais rendus en texte; les niveaux et stocks incertains sont explicitement distingués.
- Les profils de progression stockent des objectifs et un mode de données; l'écran Progression Coach les expose. Il faudra éviter de maintenir un second objectif contradictoire dans le tableau de bord.
- Les informations alliance/serveur existent dans l'espace Alliance, mais leur affichage sur le tableau de bord nécessite de relier proprement le profil actif à son identité joueur.
- Aucun registre dédié des achats de packs n'a été identifié dans les données Android examinées. Cette partie nécessite un modèle local par profil, un écran de saisie/édition et une option de confidentialité/masquage.

## Règles de conception

- Mobile d'abord : cartes compactes, grille adaptative, hiérarchie visuelle forte, espaces et icônes cohérents.
- Palette sombre déjà utilisée par l'application, avec une couleur d'accent limitée et des couleurs de statut réservées aux états réels.
- Éviter les longs paragraphes sur l'accueil; afficher le détail dans les écrans spécialisés.
- Les jauges ne sont permises que si une valeur actuelle et une cible fiables existent.
- Ne pas confondre puissance globale du compte et puissance d'un héros/robot.
- Les achats sont strictement facultatifs, privés par défaut, et n'influencent jamais les conseils de progression.
- Toutes les chaînes nouvelles doivent respecter la localisation existante; les tests de localisation seront ajoutés avant validation.

## Plan d'implémentation

1. Extraire un modèle de présentation du tableau de bord à partir des données déjà disponibles; identifier clairement les valeurs inconnues et incertaines.
2. Recomposer l'accueil Android en cartes visuelles : bannière joueur, puissance, indicateurs, objectif prioritaire, prochaine action et activité récente.
3. Relier les données de profil joueur/serveur/alliance sans mélanger les profils locaux ni les comptes connectés. Cette étape dépend de la correction d'isolation des profils déjà documentée dans `account-profile-isolation-audit.md`.
4. Ajouter un suivi facultatif des achats de packs, local et lié au profil, avec saisie manuelle, total dépensé, suppression/export et possibilité de masquer la section.
5. Ajouter tests du modèle, tests UI/localisation et vérifier les petits écrans; lancer les compilations/tests seulement après un lot cohérent afin de préserver le quota Actions.

## Hors périmètre

- Aucun achat dans le jeu, paiement ou connexion à une boutique.
- Aucune détection automatique des dépenses depuis Google Play ou le jeu.
- Aucune recommandation d'achat ou classement des joueurs selon leur dépense.
- Aucun chiffre, rang, pseudo, alliance ou progression inventé pour remplir une carte.


## Direction visuelle approuvée — 2026-12-09

Direction choisie à partir des propositions A, B, D et E : bleu futuriste dominant, accents dorés pour les objectifs et statuts premium, arrière-plan inspiré de l'univers stratégique du jeu et touches néon cyan/violet. La maquette de référence est une inspiration de composition, pas une source de données.

### Première tranche Android livrée

- Ajout en tête de `DashboardScreen` d'une carte d'accueil sombre bleu profond, avec hiérarchie visuelle, icône de profil, puissance mise en évidence et trois indicateurs Héros / Ressources / Robots.
- Les valeurs proviennent exclusivement du profil actif déjà transmis à l'écran. Les données absentes restent affichées comme non renseignées; une puissance incertaine porte un avertissement.
- Le bloc de capture, les objectifs existants et les fonctions d'administration restent en place sous cette nouvelle synthèse.

### Reste à réaliser

- Recomposer les objectifs et la prochaine action sous forme de cartes compactes avec progression fiable uniquement.
- Ajouter les accès visuels Héros / Troupes / Équipements / Recherche selon les écrans réellement présents.
- Relier pseudo, serveur et alliance seulement quand l'identité du profil est fiable et isolée.
- Concevoir le suivi facultatif des packs et dépenses par profil, sans recommandation d'achat.
- Valider les icônes, les traductions, les petits écrans et le rendu sur appareil; aucune compilation ni test automatisé n'a encore été lancé pour cette tranche.


### Deuxième tranche Android — carte « Prochaine étape »

Ajout d'une carte de recommandation en tête du tableau de bord, calculée uniquement depuis les données connues du profil actif. Priorité déterministe : mesurer le QG/prison si le niveau n'est pas confirmé; sinon préparer le prochain niveau si une entrée existe dans la table; sinon compléter les profils héros, renseigner l'inventaire, compléter le profil robot, puis consulter événements/conseils. Les libellés expliquent l'action sans inventer de ressources, de temps ni de gain de puissance. Les recommandations ne déclenchent aucune dépense.

La compilation et les tests restent à faire lors d'une validation groupée, pour limiter les exécutions Actions.


### Troisième tranche Android — carte « Objectifs en cours »

La section des objectifs a été différenciée visuellement : fond bleu profond, en-tête cyan, icône de trophée dorée et hiérarchie compacte. Le contenu métier existant est conservé : objectifs calculés à partir des données du profil, avertissements sur les valeurs incertaines, prérequis et stocks confirmés. Aucune jauge de progression n'a été ajoutée tant qu'une paire actuelle/cible fiable n'est pas disponible; cela évite de donner une fausse impression d'avancement.

Commit : `9d650e6`. Aucun test ni build lancé dans ce lot.


### Quatrième tranche Android — jauge réelle de complétion des héros

Ajout d'une jauge dans la carte « Objectifs en cours » uniquement lorsqu'au moins un héros est suivi. Le numérateur reprend les profils qui possèdent les champs requis par le contrôle existant (niveau, étoiles, puissance et compétences); le dénominateur est le nombre de héros du profil actif. Aucun pourcentage n'est affiché quand la liste est vide. Commit Android : `2188d5a`. Pas de test/build exécuté.


### Cinquième tranche Android — raccourcis réellement reliés

Ajout d'une grille « Accès rapides » sur le tableau de bord, avec navigation directe vers les écrans déjà présents dans l'application : Héros, Robots, Ressources et Améliorations. Les destinations utilisent l'état de navigation existant (`currentTab`); aucun bouton décoratif ou écran fictif n'a été ajouté. Troupes, Équipements et Recherche restent exclus car aucun écran autonome correspondant n'a été confirmé dans la navigation actuelle.

Commits Android : `5266da0` et `48f53ca` (qualification explicite du type de bordure). Aucun test/build exécuté.


### Sixième tranche Android — activité récente

Ajout d'une carte « Activité récente » basée uniquement sur les analyses réellement enregistrées dans le profil actif : jusqu'à trois captures triées par horodatage ISO, leur résumé/type/date, et la dernière puissance confirmée. Un écart de puissance n'est affiché que si deux captures distinctes contiennent des mesures numériques non incertaines. En l'absence de données fiables, la carte l'indique sans inventer d'activité.

### Rappel à conserver dans le chantier — visuel de référence

La création d'une nouvelle maquette illustrée du tableau de bord reste à faire. La tentative du 9 décembre 2026 a été bloquée par le quota d'images du compte (réouverture annoncée après 00:37 le 10 décembre 2026). Ne pas considérer la maquette précédente comme une validation visuelle finale; reprendre une génération quand le quota le permettra, puis vérifier que le rendu correspond bien à l'interface Android réelle. Aucun visuel généré ne doit remplacer l'implémentation ou les tests sur appareil.


### Septième tranche Android — événements réellement enregistrés

La carte « Activité récente » affiche maintenant jusqu'à trois événements du profil actif, triés par date de mise à jour (ou date d'événement à défaut). Le nom, la date, le score et les notes ne sont montrés que s'ils sont présents dans les enregistrements existants. Aucun événement n'est créé automatiquement et aucune donnée d'un autre profil n'est ajoutée à l'écran.

Commit Android : `7ca715d`. Aucun build/test exécuté.
