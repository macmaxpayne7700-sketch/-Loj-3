# Lots 488 à 492 — journal d'événements et sauvegardes

Branche : `android/rebuild-from-main`
Base : `d980fd418083b23a30339a8906d77665e41a24df`

## Lot 488 — validation des dates du journal SvS/événements

**CORRECTION INTÉGRÉE**
- Le journal enregistrait auparavant le texte de date tel quel.
- Ajout de `isValidEventJournalDate` : format canonique obligatoire `AAAA-MM-JJ`, validation stricte du calendrier (jour/mois réels et années bissextiles).
- Le formulaire affiche le format attendu et signale les dates invalides.
- L'enregistrement est désactivé tant que la date n'est pas valide ; une garde est également appliquée au clic.
- Les anciennes entrées déjà stockées ne sont pas modifiées ni supprimées.

Commit : `485dc615` (validation pure), `b7f50e9f` (formulaire).

## Lot 489 — tests dates

**ÉCRITS — NON EXÉCUTÉS**
- Dates valides, dont le 29 février d'une année bissextile.
- Dates impossibles (29 février non bissextile, 31 avril, mois 13).
- Formats ambigus/non canoniques et texte libre rejetés.

Commit : `c5adecda`.

## Lot 490 — restauration cloud historique sans progression

**AUDITÉ — PROTECTION EXISTANTE**
- Les anciennes lignes cloud sont décodées comme enveloppe avec `progressionProfile = null`.
- Le callback de restauration reçoit explicitement la progression nullable.
- Le comportement actuel évite de fabriquer une progression vide à partir d'une absence de champ ; il ne faut pas transformer `null` en objet vide.
- Le code appelant doit préserver la progression locale existante quand la valeur est nulle. Ce parcours doit rester couvert par un test d'intégration avant toute modification.

**À FAIRE**
- Test complet du callback de restauration : cloud moderne remplace le profil de progression correspondant ; ancienne ligne sans progression conserve la progression locale ; changement de compte bloque l'opération.
- Aucun changement de politique de restauration effectué dans ce lot.

## Lot 491 — transfert TUS et intégrité

**CORRECTION PRÉCÉDENTE CONFIRMÉE**
- Les offsets serveur réconciliés après un PATCH ambigu sont maintenant bornés au bloc actif.
- Les tests unitaires associés sont présents mais non exécutés.
- Les essais de panne réseau et de serveur TUS restent requis pour vérifier la reprise après réception partielle/complète et après finalisation distante.

## Lot 492 — captures et transfert complet

**CONTRÔLE OPÉRATIONNEL**
- Le ZIP couvre les images déjà référencées par les analyses, pas toutes les captures temporaires ni l'inbox non traitée.
- Avant transfert : vider/traiter les analyses en attente, contrôler les images du profil, exporter le ZIP, puis vérifier l'import et l'ouverture des images sur la tablette.
- Le téléphone source doit rester disponible jusqu'à cette vérification.

## Bilan

- **CORRIGÉ :** saisie libre des dates d'événement remplacée par validation calendaire stricte.
- **TESTS ÉCRITS :** tests unitaires des dates, non exécutés.
- **AUDITÉ :** compatibilité cloud historique, reprise TUS, limites d'archivage des captures.
- **À FAIRE :** tests d'intégration restauration cloud et TUS, essais réels du transfert sur deux appareils.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** anciennes entrées du journal, profils, captures, données cloud, secrets, migrations appliquées et projet Supabase.
- `main` intact ; lots K et N réservés à la validation finale et à la génération APK.
