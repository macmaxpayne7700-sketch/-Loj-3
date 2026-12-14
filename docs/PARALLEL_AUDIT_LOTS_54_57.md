# Lots parallèles 54 à 57 — audits ciblés des groupes C, G/H, J et D

Date : 14/12/2026
Branche : `android/rebuild-from-main`
Périmètre : audits en parallèle, sans modifier le code applicatif.

## Lot 54 — Groupes G/H : langues et couverture de localisation
**Statut : AUDITÉ — écart confirmé.**
- L'enum `AppLanguage` dans `model/GameModels.kt` ne contient que FR, TR, RU, ZH, DE et EN.
- Les sélecteurs basés sur `AppLanguage.entries` n'exposent donc que six langues. ES, IT, JA et KO ne sont pas des valeurs actives.
- `AllianceScreenRestored.kt` possède un helper de traduction avec paramètres IT/JA/KO, mais son `when` ne traite que les six valeurs existantes : les trois paramètres supplémentaires ne sont jamais sélectionnés.
- `ResourcesScreen.kt` a de nombreuses sections localisées pour les six langues. Ajouter seulement trois entrées à l'enum laisserait de nombreuses chaînes sans traduction.
- Décision : pas d'ajout partiel. Il faut une matrice de couverture écran/chaînes FR, EN, DE, TR, RU, ZH, IT, JA, KO, sans espagnol, puis tests d'exhaustivité des `when` et du contenu visible.
- **À FAIRE** : inventaire exhaustif des chaînes et traduction complète des neuf langues souhaitées.

## Lot 55 — Groupe C : mémoire du ZIP et staging disque
**Statut : AUDITÉ — risque mémoire confirmé, aucune régression de validation constatée.**
- Export : `readImage()` charge chaque image dans un `ByteArray`; `imageBytes` conserve les images uniques en mémoire. Les alias d'URI réutilisent les mêmes objets lorsque le SHA-256 est identique.
- Export : les entrées sont ensuite copiées dans une seconde map `entries` (les tableaux restent partagés), puis écrites par `ZipOutputStream`. Le ZIP complet est aussi matérialisé sur disque avant copie vers la destination.
- Import : le ZIP source est correctement staging sur disque et validé par `ZipFile` pour la présence du répertoire central ; ensuite `readArchive()` décompresse chaque entrée dans un `ByteArrayOutputStream` et conserve tous les tableaux dans une map jusqu'à validation/restauration.
- Les limites physiques, par entrée, agrégées, les noms, doublons, empreintes et contrôles transactionnels restent en place. Ne pas les affaiblir.
- Décision : staging fichier par image à l'export et à l'import, calcul SHA-256 en streaming, déduplication par empreinte, conservation en mémoire seulement du manifeste et des profils JSON ; conserver validation complète avant mutation SharedPreferences et rollback.
- **À FAIRE** : refactor progressif export/import, nettoyage crash-safe et tests disque plein, annulation, hash, rollback, reprise après crash. Pas de refactor risqué dans ce lot.

## Lot 56 — Groupe J : notifications Alliance / changement d'appartenance
**Statut : AUDITÉ — protection côté client présente ; fenêtre de course serveur toujours ouverte.**
- Android exige une permission de notification, un compte actif non vide, un destinataire non vide, l'égalité des deux identifiants et un corps de message avant affichage. Les tests couvrent ces cas.
- Edge Function : authentifie l'émetteur, vérifie qu'il est l'auteur du message et R4/R5, filtre les destinataires par appartenance active, puis récupère les tokens et envoie les push.
- Écart : l'appartenance est vérifiée une seule fois avant la récupération des tokens et l'envoi parallèle. Un membre peut quitter l'alliance après cette lecture et avant l'envoi. Le filtre client protège contre un compte destinataire différent, mais ne prouve pas l'appartenance encore active au moment de la livraison.
- Décision : pour une garantie forte, déplacer la décision d'éligibilité et la création d'un lot de livraison dans une opération serveur atomique/transactionnelle, ou refaire une vérification aussi proche que possible de l'envoi en reconnaissant que la course ne sera pas totalement supprimée sans transaction. Ne pas supprimer de tokens sur une erreur FCM générique.
- **À FAIRE** : concevoir l'idempotence, le comportement lors d'un départ simultané, puis tester avec deux comptes réels après déploiement autorisé et secret FCM configuré. Le code de la fonction existe dans le dépôt ; le déploiement et le secret ne sont pas confirmés.

## Lot 57 — Groupe D : Usage Access et cycle de vie
**Statut : AUDITÉ — logique incrémentale présente ; test d'intégration permission à compléter.**
- `UsageStatsDetector` vérifie la permission Usage Access via AppOps et maintient `lastQueriedAt` sous verrou.
- La lecture incrémentale reprend avec un chevauchement de 2 secondes, est bornée à 24 heures et utilise les événements ACTIVITY_RESUMED / ACTIVITY_PAUSED / ACTIVITY_STOPPED sur Android Q+.
- `resetForegroundState()` remet à zéro le curseur et le réducteur d'état.
- Les tests unitaires du réducteur ne démontrent pas à eux seuls le comportement réel quand l'utilisateur révoque Usage Access pendant que le service tourne puis le réactive.
- **À FAIRE** : test instrumenté/integration ou procédure manuelle reproductible : permission révoquée pendant activité, arrêt/effacement état, retour de permission, reprise sans faux premier plan ni événement périmé. Ne pas inventer une priorité pour les événements de même horodatage.

## Synthèse des statuts
| Lot | Groupe | Résultat |
|---|---|---|
| 54 | G/H | 6 langues actives ; 9 langues demandées non couvertes ; ES exclu |
| 55 | C | ZIP staging source présent, mais images décompressées/chargées gardées en mémoire |
| 56 | J | filtre client et contrôle serveur présents ; course départ/envoi non atomique |
| 57 | D | curseur incrémental et reset présents ; scénario révocation/réactivation à tester |

## Hors périmètre de ce lot
- Aucun code applicatif, schéma Supabase, Edge Function déployée, secret, compte, profil, archive ou donnée joueur modifié.
- Aucun test, build, APK ou workflow GitHub Actions exécuté ; quota conservé.
- Groupes K (validation finale) et N (APK final) toujours réservés.
