# Lots 568 à 572 — nettoyage cloud, verrouillage et contrôle des fonctionnalités

Branche : `android/rebuild-from-main`
Base : `fa26700953c652d68c8a0b3489f242f109ec2aaa`

## Lot 568 — empêcher le nettoyage d'une archive cloud fraîche

**CORRECTION INTÉGRÉE — TEST AJOUTÉ, NON EXÉCUTÉ**

Le nettoyage des ZIP cloud abandonnés ne supprime désormais que les fichiers générés de plus de 24 heures. Une archive fraîchement créée ne peut donc plus être supprimée dans la courte fenêtre précédant la sauvegarde de son checkpoint TUS.

Le test de nettoyage existant marque maintenant explicitement l'archive à supprimer comme ancienne. Un nouveau test vérifie qu'un ZIP récent est conservé.

Commit code : `0a20a03d7410aff03a5f56e72819e7ecf460c57d`  
Commit test : `875af0dfd2d070f74e893eb65489daf20f9efd64`

## Lot 569 — sérialiser la création du ZIP avec le nettoyage

**CORRECTION INTÉGRÉE**

`exportToCacheFile` exécute désormais la création du fichier et son export sous `BackupStorageCoordinator.withExclusive`, le même verrou que le nettoyage. Le verrou est réentrant : l'appel interne à `exportToUri` peut reprendre le verrou sans interblocage.

Cette protection ferme la fenêtre entre la création du fichier et le début de l'écriture ZIP. Le délai de 24 heures du lot 568 protège aussi la période après le retour de la fonction, avant l'enregistrement du checkpoint TUS par l'appelant.

Commit : `b7bd6742873a1321eafc4572a5296d30bd672995`

## Lot 570 — tests du cycle de vie des archives

**TEST AJOUTÉ, NON EXÉCUTÉ**

- archive ancienne au nom exact : supprimée ;
- ZIP sans rapport : conservé ;
- fichier temporaire au suffixe différent : conservé ;
- archive cloud récente : conservée.

Aucun test exécuté dans cette série.

## Lot 571 — garde des captures avant sauvegarde/restauration

**AUDITÉ — PROTECTIONS EXISTANTES**

Les tests `BackupCaptureQueueGuardTest` couvrent les captures en attente ou en erreur, les inbox MediaProjection et partage, les valeurs mal formées et la quarantaine. Les lots précédents ont déjà étendu le contrôle aux profils inactifs et aux files non résolues.

**À FAIRE :** validation instrumentée sur Android réel, notamment après redémarrage et révocation de permission. Ne pas considérer le transfert réel comme validé.

## Lot 572 — état des écrans et fonctionnalités de navigation

**AUDITÉ — PAS DE RESTAURATION SUPPOSÉE**

Le code de navigation contient déjà les onglets Tableau, Héros, Robots, Ressources, Conseils/Événements, Codes, Idées, Historique, Paramètres et Alliance. Les sous-onglets Ressources incluent notamment préparation SvS et objectifs. Le dépôt contient aussi `GiftCodeRepository` et `ImprovementRequestsScreen`.

Cela confirme la présence de ces entrées dans le code, pas leur parité complète avec l'ancien dépôt ni leur validation visuelle sur appareil. Les différences de présentation, icônes de ressources/saison, contenu des écrans, langues et bouton de déconnexion restent à comparer et valider avant de les déclarer restaurés.

## Bilan

- **FAIT :** nettoyage limité aux ZIP cloud générés âgés de plus de 24 heures.
- **FAIT :** création et écriture de l'archive sérialisées avec le nettoyage.
- **TESTS ÉCRITS :** préservation d'un ZIP récent et suppression d'un ZIP ancien ; non exécutés.
- **AUDITÉ :** garde des captures et présence des onglets principaux.
- **À FAIRE :** tests Android réels, parité visuelle/fonctionnelle avec l'ancien dépôt et transfert complet téléphone → tablette.
- **NON EXÉCUTÉ :** tests, lint, build, GitHub Actions et APK.
- Aucune donnée joueur, capture, archive cloud existante, clé, secret ou migration Supabase distante modifiée.
- `main` intacte ; téléphone source à conserver ; quota Actions et lots K/N réservés.
