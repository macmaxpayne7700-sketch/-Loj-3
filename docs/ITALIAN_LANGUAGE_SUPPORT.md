# Support de la langue italienne — septième langue

## Décision
L'italien est ajouté comme septième langue de l'application, sans retirer le français, l'anglais, l'allemand, le turc, le russe ou le chinois.

- Code de langue : `it`
- Libellé dans le sélecteur : `IT`
- Préfixe Wiki configuré : `/it`
- Le sélecteur de langue est alimenté par `AppLanguage.entries` : l'italien y apparaît automatiquement.

## Écrans et contenus raccordés
- Navigation principale et sous-onglets Ressources.
- Tableau de bord : titre de bannière prison, accueil du Coach, statistiques, raccourcis, rôles, permissions et états d'accessibilité.
- Conseils du Coach : briefs d'événements et messages de secours, ainsi que la locale italienne pour les recherches.
- Profils Héros et Robots, rôles d'alliance.
- Ressources : journal d'événements, bâtiments, calculateurs Forticlad, routines, préparation SvS et objectifs.
- Paramètres : langue, sauvegardes, boutique et autorisations.
- Cartes de sauvegarde cloud, compte Supabase et demandes d'amélioration : branche italienne activée pour les textes italiens déjà fournis.

## Tests ajoutés
- Vérifie que l'application expose sept langues et que le code italien est `it`.
- Vérifie le titre italien de la bannière du tableau de bord.
- Vérifie que le brief du Coach pour Tumulte est bien en italien.

## Validation différée
Les tests, la compilation, le lint et la génération APK ne sont pas exécutés pendant les lots. Ils restent prévus dans la validation globale avant l'APK de contrôle.
Aucun workflow GitHub Actions n'a été déclenché. La branche `main` n'est pas modifiée.
