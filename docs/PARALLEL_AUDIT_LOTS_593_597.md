# Lots 593 à 597 — vérification des frontières TUS et du transfert cloud

Branche : `android/rebuild-from-main`  
Base : `1346a92e99da00f46a72099ede4f589feb6516e1`

## Lot 593 — couverture exhaustive des offsets TUS

**TEST ÉCRIT — NON EXÉCUTÉ**

Ajout d'un test déterministe parcourant toutes les tailles d'archives de 1 à 64 octets, chaque position de départ, chaque longueur de chunk valide et tous les offsets serveur dans le chunk. Pour chaque fenêtre, le test vérifie aussi le rejet des offsets immédiatement avant et après le chunk. Il complète les cas existants sur les chunks partiels, archives vides et limites de `Long`.

Commit : `3954a88973d5f0c8008a025734ebee7e0a73b4b0`.

## Lot 594 — confirmation de présence dans l'historique cloud

**AUDITÉ**

La confirmation de présence exige le chemin exact de l'objet et son SHA-256 exact. Un chemin différent, un digest différent ou un historique vide ne peut pas faire passer l'envoi pour vérifié. Les tests existants couvrent ces trois cas et le cas positif.

## Lot 595 — séparation envoi terminé / historique vérifié

**AUDITÉ**

L'achèvement de l'envoi TUS et la vérification ultérieure de l'historique cloud restent deux états distincts. Une réponse de transfert réussie seule ne doit pas être présentée comme une archive vérifiée dans l'historique. La vérification exacte path+digest doit être acquise séparément.

## Lot 596 — intégrité de restauration multi-profils

**AUDITÉ**

Les tests ZIP existants couvrent la restauration de plusieurs profils, du profil actif, des progressions Coach distinctes, des images référencées, ainsi que les échecs d'import qui doivent préserver les préférences et profils déjà présents. Ces tests sont écrits mais non exécutés ; la validation sur appareil n'est pas acquise.

## Lot 597 — transfert réel entre appareils

**À FAIRE — BLOQUANT AVANT VALIDATION FINALE**

Aucun test automatisé ne remplace encore l'export depuis le téléphone source, l'envoi cloud, le téléchargement et l'import sur la tablette. Il reste à comparer les profils, héros, robots, ressources, Coach, routines, Alliance et images/captures, puis à vérifier la reprise après interruption. Conserver le téléphone source jusqu'à validation complète.

## Exécution et sécurité

- Tests ajoutés mais **non exécutés** ; aucun lint/build/Actions/APK lancé.
- Quota Actions et lots K/N réservés.
- Aucune donnée joueur, capture réelle, archive cloud, clé, secret ou migration Supabase modifié.
- `main` intacte.
