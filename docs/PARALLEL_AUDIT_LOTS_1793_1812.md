# Groupe parallèle — lots 1793 à 1812
## Prise en charge complète de l’italien dans le Coach serveur

Branche : `android/rebuild-from-main`

### Défaut confirmé

L’application Android propose sept langues, dont l’italien, mais le serveur tactique définissait `TargetLang` avec six valeurs seulement. Les routes de capture/enrichissement, de conseils tactiques, de catalogue de héros et d’enrichissement des héros rejetaient ou remplaçaient `it` par `fr`. Plusieurs messages de secours du Coach étaient également codés uniquement en français.

Le défaut touchait aussi bien les réponses normales que les réponses de repli : intitulés d’événements, ratios non validés, messages Tumulte, recommandations, compositions vides et informations sur les robots.

### Corrections effectuées

1. Ajout de `it` au type serveur `TargetLang`.
2. Acceptation de l’italien lors de l’enrichissement des héros après analyse d’une capture.
3. Acceptation de l’italien sur la route de conseils tactiques.
4. Acceptation de l’italien pour le catalogue de héros.
5. Acceptation de l’italien pour l’enrichissement détaillé des héros.
6. Ajout d’une stratégie de préfixe de langue pour les pages LojWiki : utilisation de la source canonique lorsque la page italienne n’est pas disponible, sans forcer une URL localisée inexistante.
7. Ajout des noms italiens pour Trial Cage, Crystal Clash, Conquête du Mare di Sabbia, SvS, Tumulte, Gold Hunter et Gorilla Legion.
8. Traduction italienne du message indiquant qu’aucun ratio n’a été validé pour le rôle.
9. Traduction italienne de l’avertissement de ratio universel non confirmé pour le Tumulte.
10. Traduction italienne du ratio validé Boucliers/Bombardiers/Tireurs.
11. Traduction italienne du message indiquant qu’aucune composition principale ne peut être confirmée.
12. Traduction italienne du préfixe de synthèse du Coach.
13. Traduction italienne des titres et détails des six catégories de recommandations.
14. Traduction italienne des sept motifs structurés de recommandation.
15. Ajout du libellé italien des héros concernés.
16. Traduction italienne de la synthèse de réponse serveur.
17. Traduction italienne du texte de composition principale validée.
18. Ajout d’un message italien lorsque des robots ont été détectés mais qu’aucune sélection fiable n’a été retournée.
19. Ajout d’un message italien lorsque les données robot sont absentes.
20. Ajout de messages de secours localisés pour les ratios génériques non déterminables, sans transformer une absence de données en recommandation inventée.

### Tests ajoutés

Nouveau fichier : `scripts/test-coach-locales.mjs`

Le test contractuel vérifie :
- la présence de l’italien dans le type de langue serveur ;
- l’acceptation de l’italien sur les quatre points d’entrée concernés ;
- la présence d’une entrée italienne dans les cartes de langues typées ;
- l’utilisation des messages italiens de secours pour les réponses Coach.

Commande ajoutée dans `package.json` :
`npm run test:coach-locales`

Les tests n’ont pas été exécutés, conformément à la consigne de différer la validation globale jusqu’à la fin des groupes.

### Fichiers modifiés

- `server.ts`
- `scripts/test-coach-locales.mjs`
- `package.json`

### Préservé

- Les règles Cage et Tumulte restent distinctes.
- Aucun ratio Tumulte universel n’a été inventé.
- Les ratios Cage existants restent soumis aux validations déjà présentes côté serveur.
- Les restrictions de roster (héros confirmés uniquement) restent inchangées.
- Aucun profil, compte, capture, archive ou donnée Supabase n’a été modifié.
- Aucun build, lint, test, APK ou workflow Actions n’a été lancé.
- La branche `main` n’a pas été modifiée.

### Suite recommandée

Poursuivre l’audit des recommandations Cage pour intégrer et tester les observations tactiques fournies par le joueur sur ADA et EDWIN, puis poursuivre les améliorations de capture/OCR robot sans attribuer de statistiques à partir d’indices visuels insuffisants.
