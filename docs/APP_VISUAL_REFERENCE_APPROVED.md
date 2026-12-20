# Références visuelles approuvées — Land of Jail Assistant

**Statut : référence de conception à respecter.** Ces captures ont été fournies et confirmées par l'utilisateur le 19 décembre 2026. Elles priment sur les maquettes improvisées et sur toute interprétation antérieure contradictoire.

## 1. Identité graphique et icônes saisonnières

La première capture présente la section « 3. Identité graphique validée » et les quatre déclinaisons saisonnières :

- **Hiver** : portrait détaillé d'un loup blanc/gris, yeux bleus lumineux, neige et ambiance glacée bleue.
- **Printemps** : portrait détaillé d'un loup gris et blanc, yeux verts, fleurs roses/jaunes et végétation printanière.
- **Été** : portrait détaillé d'un loup brun/doré, yeux ambrés, lumière solaire orange et végétation estivale.
- **Automne** : portrait détaillé d'un loup brun/gris, yeux ambrés, feuillage orange et lumière automnale.

Règles explicites visibles dans la capture :
- Pas de bateau ni de château.
- Le loup est l'emblème principal.
- Garder une identité de loup cohérente entre les saisons ; seuls le traitement, les couleurs et les éléments saisonniers changent.

Précisions confirmées par l'utilisateur dans la conversation :
- **Aucun casque, aucune coiffe** sur le loup de l'icône.
- Ne pas remplacer le loup détaillé par une tête géométrique ou un pictogramme simplifié.
- Ne pas ajouter de bateau, château ou décor qui détourne l'emblème.

## 2. Tableau de bord mobile de référence

La deuxième capture est la référence du tableau de bord. Elle montre un téléphone avec une interface sombre bleu nuit, accents bleus et dorés, cartes à bords arrondis et une présentation dense mais lisible.

### En-tête
- Emblème du loup dans un médaillon à gauche.
- Titre « LAND OF JAIL ASSISTANT ».
- Accès paramètres et langue.

### Carte joueur
- Portrait du joueur.
- Nom modifiable.
- Serveur, alliance et rang.
- Alliance issue du profil/choix du joueur : **ne jamais coder YRo en dur**.
- Carte de puissance mise en évidence.

### Sections du tableau de bord
- **Mes objectifs** : objectifs suivis automatiquement, avec progression visuelle et accès au détail.
- **Coach IA** : carte dédiée avec emblème du loup, conseil contextualisé et accès au conseil.
- **Événements** : événement en cours, échéance et détails.
- **Ressources** : valeurs lisibles, sans doublons.
- **Packs** : facultatifs, sans achat imposé.

### Navigation
La maquette affiche en bas : Accueil, Héros, Objectifs, Alliance, Profil.
Conserver un accès permanent à l'accueil et les raccourcis rapides déjà demandés par l'utilisateur. Ne pas multiplier les onglets au-delà de ce qui est utile ni supprimer les raccourcis existants.

## 3. Principes fonctionnels associés aux visuels

- Les objectifs doivent être proposés et suivis automatiquement par le Coach, pas dépendre d'une saisie manuelle comme parcours normal.
- La puissance doit être reconnue depuis les données/captures du jeu et affichée dans la carte joueur.
- Le profil et l'alliance sont dynamiques ; aucune alliance n'est préremplie en dur.
- Les ressources ne doivent pas apparaître deux fois.
- Les icônes d'information (ⓘ) doivent être présentes sur les fonctions importantes.
- Les packs restent optionnels.
- L'écran doit rester lisible sur téléphone.

## 4. État de l'intégration Android — audit du 19 décembre 2026

Les quatre portraits saisonniers de la référence « Icônes de loup au fil des saisons » ont été recadrés individuellement et inspectés : les quatre visages sont visibles, sans casque, sans coiffe et sans texte intégré. Les recadrages sont actuellement des fichiers de préparation locaux ; ils ne sont pas encore des ressources suivies par Git dans l'application.

Constats vérifiés dans le code Android de la branche `android/rebuild-from-main` :
- `AndroidManifest.xml` déclare quatre alias saisonniers, mais les icônes pointent encore vers les ressources vectorielles simplifiées existantes.
- `ic_launcher_foreground.xml` dessine une tête géométrique : elle ne respecte pas la demande d'un portrait de loup détaillé.
- `DashboardScreen.kt` affiche une initiale dans la carte joueur et utilise l'icône de lancement comme mascotte du Coach ; l'en-tête n'a pas encore le médaillon du loup.
- Le thème bleu nuit/or est présent et les raccourcis rapides sont conservés, mais cela ne suffit pas à valider le tableau de bord final.

**À faire avant validation :** intégrer les quatre portraits comme ressources Android adaptées aux lanceurs, faire utiliser le vrai portrait par le Coach et l'en-tête, remplacer l'initiale par le portrait de profil lorsqu'il existe (avec repli propre), puis produire et comparer des captures d'écran Android réelles. Aucun APK intermédiaire.

## 5. Contrôle avant validation

Ne pas déclarer la correction terminée sur la seule base d'une compilation. Comparer les vrais écrans Android à cette référence, vérifier les données dynamiques et les raccourcis, puis présenter les captures réelles à l'utilisateur.

**Règle de livraison : aucun APK intermédiaire.** Construire uniquement l'APK final après corrections, tests complets et validation visuelle.
