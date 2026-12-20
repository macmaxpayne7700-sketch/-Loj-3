# Lot 416 — extraction OCR prudente des statistiques robot

Date : 2026-12-14  
Branche : `android/rebuild-from-main`

## Correction intégrée

Le parseur local associait déjà un nom de robot connu et un niveau explicitement présent sur la même ligne. Il laissait systématiquement la puissance et la rareté vides, même lorsque leur libellé et leur valeur étaient lisibles sur cette ligne.

Le parseur extrait désormais :
- la puissance lorsqu'un libellé explicite (`Power`, `Combat Power`, `Robot Power`, `Puissance`) et une valeur numérique suivent le nom du robot sur la même ligne ;
- la rareté lorsqu'un libellé explicite (`Rarity`, `Rarete`, `Rar.`, `Stars`, `Étoiles`) et une valeur reconnue suivent le nom sur la même ligne.

## Protections conservées

- Aucun chiffre isolé n'est rattaché à un robot.
- Une statistique présente sur une ligne voisine n'est pas attribuée au robot.
- L'enregistrement OCR reste marqué incertain : l'extraction locale ne vaut pas confirmation humaine.
- Les compétences ne sont pas inventées ni extraites sans délimitation fiable de leur bloc.
- Les données déjà confirmées manuellement ne sont pas remplacées par cette extraction.

## Tests ajoutés

- Extraction des valeurs puissance et rareté étiquetées sur la même ligne que l'identité.
- Non-association des valeurs placées sur les lignes suivantes.
- Les tests existants continuent de couvrir l'absence de statistiques inventées à partir de nombres voisins, l'alias Phantom Cat et le niveau isolé.

## Limites / validation

Cette amélioration ne reconstitue pas encore les compétences, bonus/modules, portraits ou coordonnées des blocs. Les captures réelles multilingues restent nécessaires pour étendre les libellés sans augmenter les faux positifs.

Tests écrits mais non exécutés. Aucun lint, build Gradle, workflow GitHub Actions ou APK lancé.
Aucune donnée utilisateur modifiée et aucune intervention Supabase.
