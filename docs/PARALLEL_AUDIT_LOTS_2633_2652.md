# Groupe 2633–2652 — lecture bornée des compteurs de la file cloud

Date : 16/12/2026  
Branche : `android/rebuild-from-main`

## Correctif réalisé

- Les sidecars durables `.generation` et `.acknowledged` ne contiennent qu'un entier décimal positif représentant un `Long`.
- Leur lecture est maintenant bornée à 19 chiffres, avec un contrôle supplémentaire pour détecter tout octet excédentaire.
- Les caractères non décimaux, valeurs vides, valeurs nulles, dépassements et fichiers trop longs sont rejetés.
- En cas de sidecar corrompu ou surdimensionné, les opérations d'écriture échouent de manière prudente : le snapshot en attente n'est pas remplacé et aucune génération n'est réutilisée.
- Cette lecture bornée évite de charger sans limite un fichier de compteur corrompu avec `readBytes()`.

## Tests ajoutés

- `oversizedGenerationAndAcknowledgementSidecarsFailClosed()` couvre un compteur de génération de 20 chiffres et un registre d'acquittement artificiellement surdimensionné.
- Vérifie que le snapshot existant est conservé et reste lisible lorsque seul le compteur de génération est invalide.
- Vérifie qu'une écriture suivante est refusée lorsque le registre d'acquittement est invalide.
- Tests ajoutés mais **non exécutés**, conformément à la consigne de différer la validation globale.

## Périmètre

- Aucun changement au protocole réseau, au transfert Supabase, à la stratégie de synchronisation ou au format du snapshot.
- Aucun profil, compte, session ou contenu cloud n'a été modifié.
- Aucun test, compilation, build, lint, GitHub Actions ou APK lancé.
- Modifications limitées à `android/rebuild-from-main` ; `main` reste inchangée.

## À valider en phase finale

Exécuter les tests Robolectric de la file cloud, puis la suite complète et les scénarios de reprise après corruption/perte de processus sur appareil.
