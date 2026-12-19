# Audit UI Android — aides contextuelles et identité visuelle

Date : 19 décembre 2026  
Branche : `android/rebuild-from-main`  
Périmètre : Android uniquement. Aucun changement de `main`, du dépôt GitHub 1, de Render ou de Supabase.

## État constaté à l'audit

Les éléments suivants ont été relevés lors de l'audit UI précédent et restent à traiter :

- Le menu de navigation global et le retour direct au tableau de bord ont été ajoutés dans le lot D1 ; les raccourcis existants du tableau de bord doivent rester disponibles.
- Le tableau de bord a reçu une carte de profil dynamique (nom, serveur, alliance, rang) dans le lot D2.
- Les écrans Robots, Héros et Ressources n'ont pas encore une aide contextuelle ⓘ homogène et localisée.
- Les aides existantes dans Paramètres et Conseils sont partielles et ne constituent pas une couverture complète.
- Les icônes saisonnières disposent d'alias Android, mais les variantes actuelles sont des têtes de loup simplifiées et ne correspondent pas encore au visuel Viking demandé.
- Le manifeste utilise encore l'icône hiver par défaut ; le changement d'alias après démarrage peut créer un bref décalage à la première ouverture.
- Aucun écran de lancement illustré (splash) saisonnier dédié n'a été identifié dans l'audit précédent.

## Règles d'implémentation des aides ⓘ

1. Créer un composant commun réutilisable plutôt que recopier des icônes et dialogues dans chaque écran.
2. Chaque aide doit expliquer la fonction réelle de la commande, les données requises, les limites et les conséquences d'une action.
3. Ne pas afficher d'aide vide ou générique : si une fonction n'a pas encore été implémentée, l'indiquer clairement.
4. Localiser les textes dans les sept langues UI actives : français, anglais, allemand, turc, russe, chinois et italien.
5. Ne pas activer japonais ou coréen dans l'interface générale tant que la couverture de traduction n'est pas complète.
6. Conserver les raccourcis rapides et le menu global ; l'aide ne doit pas créer de nouvel onglet de navigation.

## Couverture minimale attendue

- Tableau de bord : puissance, profil, serveur/alliance, raccourcis et état de synchronisation.
- Robots : reconnaissance, niveau de confiance OCR, statistiques et limites de détection.
- Héros : possession, étoiles/niveaux, compétences et distinction entre données confirmées et estimées.
- Ressources : inventaire, dédoublonnage, objectifs et calculs.
- Coach/Conseils : mode d'événement, rôle (leader/participant/garnison/renfort), sources et confiance des recommandations.
- Captures : autorisation Android, confidentialité, reprise après échec et suppression des fichiers temporaires.

## Critères d'acceptation

- Un seul composant d'aide partagé, accessible au clavier et au lecteur d'écran, avec libellé localisé.
- Les textes sont présents dans les sept langues actives, sans fallback silencieux vers le français.
- Chaque écran affiche uniquement les aides correspondant aux fonctions effectivement disponibles.
- Les raccourcis existants, le bouton Accueil et le menu de navigation restent accessibles.
- Tests Compose/UI : ouverture/fermeture de l'aide, rotation, thème sombre, tailles de police et vérification des sept ressources linguistiques.
- Vérification visuelle sur appareil Android avant validation finale.

## Statut

Audit et critères enregistrés ; **aucune aide ⓘ nouvelle, icône Viking ni splash saisonnier n'est déclaré comme implémenté par ce document**. Les modifications de code et les tests restent à réaliser et à vérifier dans le lot UI dédié.
