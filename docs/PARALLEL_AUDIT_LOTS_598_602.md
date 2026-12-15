# Lots 598 à 602 — bornes et intégrité de la pagination cloud

Branche : `android/rebuild-from-main`

## Lot 598 — rejet d'une page serveur surdimensionnée

**CORRECTION INTÉGRÉE**

`nextCloudArchivePageOffset` refuse maintenant une page dont le nombre de lignes brutes dépasse la limite demandée. Sans ce contrôle, une réponse anormale de 101 lignes pour une limite de 100 pouvait faire avancer l'offset de 101 et masquer une anomalie du serveur.

Commit : `8756ad74c21e70d3fa2217b897070bf2a046a623`.

## Lot 599 — couverture des entrées de pagination

**TESTS ÉCRITS — NON EXÉCUTÉS**

Ajout de deux cas : rejet d'une page de 101 lignes pour une limite de 100, et rejet d'un offset initial négatif. Les tests existants couvrent déjà page complète, page courte, progression depuis un offset non nul, taille de page négative, limite nulle et dépassement de Int.

Commit : `4a3191b68246ced860d8094db58731af5754f23e`.

## Lot 600 — avancement basé sur les lignes brutes

**AUDITÉ**

La lecture de l'historique avance avec le nombre de lignes brutes retournées par Storage, et non le nombre d'archives qui survivent au filtrage client. Une page courte termine la pagination ; une page complète poursuit à l'offset suivant. Cela évite de répéter ou de sauter des pages lorsque certaines lignes ne sont pas reconnues comme archives.

## Lot 601 — doublons et métadonnées d'archives

**AUDITÉ**

Le parcours refuse un chemin d'archive répété entre pages. Les métadonnées de taille sont analysées strictement : valeur décimale positive, conversion sans débordement et plafond de 160 Mio. Les tests couvrent les valeurs absentes, mal formées, nulles, négatives, trop grandes et le dépassement numérique.

## Lot 602 — reprise et validation sur appareils

**À FAIRE — NON VALIDÉ SUR APPAREIL**

Le code de reprise vérifie le compte propriétaire, le chemin privé, la taille et le SHA-256 du ZIP avant de reprendre le transfert. Le test réel téléphone → cloud → tablette, les coupures réseau/processus et la comparaison de toutes les données restent à effectuer. Le téléphone source doit être conservé jusqu'à validation complète.

## Exécution et sécurité

- Tests ajoutés mais **non exécutés** ; aucun lint, build, GitHub Actions ou APK lancé.
- Quota Actions et lots K/N conservés pour la validation finale.
- Aucune donnée joueur, capture, archive cloud, clé, secret ou migration Supabase modifié.
- `main` non modifiée.
