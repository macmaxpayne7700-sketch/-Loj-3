# Coach tactique — Cage et Tumulte

Statut : spécification fonctionnelle initiale, à implémenter et valider sur les données du joueur.
Branche de travail : `android/rebuild-from-main`.
Aucune modification de `main` ni de Supabase n'est autorisée par cette spécification.

## Objectif produit

Le Coach doit produire une recommandation exploitable avant l'envoi d'une marche : héros disponibles les plus pertinents, ordre des héros, compétences de guerre réellement utiles, ratio Boucliers / Bombardiers / Tireurs, quantités exactes selon la capacité de marche, robot/bonus pertinents, et raisons du choix.

Il doit exploiter le roster réellement enregistré du joueur (héros possédés, type, étoiles, niveaux, compétences et niveaux de compétences, équipement exclusif si connu), son effectif/capacité de marche et ses résultats enregistrés. Ne jamais recommander comme possédé un héros absent du profil. Les données inconnues ou OCR incertaines doivent être signalées et ne doivent pas être transformées en faits.

Le Coach distingue les recommandations sourcées, les hypothèses communautaires et les résultats confirmés par les rapports de bataille du joueur/alliance. Il ne présente pas un ratio universel comme garanti.

## Cage — Trial Cage

Deux modes indépendants obligatoires :

### A. Je lance le rally (leader)
- Évaluer les trois héros du leader et leurs compétences de guerre, pas seulement leur puissance brute.
- Tenir compte du niveau/étoiles, de l'équipement exclusif, des conditions d'activation, des dégâts tactiques et des bonus qui augmentent les dégâts de toute la marche.
- Présenter les trois héros dans l'ordre exact des emplacements, avec le rôle et la raison de chaque choix.
- Proposer un ratio de troupes et calculer les nombres réels pour la capacité disponible.
- Ratio communautaire candidat actuellement documenté : 0/10/90 (Boucliers/Bombardiers/Tireurs) ; une variante 1/9/90 est signalée pour Ada, avec une condition de compétence qui doit être vérifiée en jeu. Le ratio 0/0/100 est également une variante observée pour certains participants. Ne pas imposer ces ratios sans contrôle de la règle et du rapport de bataille actuel.

### B. Je rejoins un rally (participant)
- Identifier le meilleur premier héros à placer en slot 1 selon sa première compétence de guerre et son niveau.
- Ne pas classer les participants sur la seule puissance globale du héros.
- Vérifier après l'entrée dans le rally que la compétence du participant est effectivement sélectionnée dans Rally Bonus / Hero Skills. L'ordre et le niveau des compétences peuvent affecter la sélection ; le Coach doit avertir si la compétence n'apparaît pas.
- Éviter les doublons de bonus de même nature lorsque le rally dispose déjà de ce bonus ; privilégier un bonus complémentaire.
- Proposer un ratio participant distinct du ratio leader et calculer les quantités. Les variantes 0/10/90 et 0/0/100 sont des candidats documentés, pas des vérités absolues.

### Données de résultat à comparer
Enregistrer séparément les dégâts personnels et les dégâts totaux du rally, le leader, les héros/compétences sélectionnés, les niveaux, le ratio et les nombres réels de troupes, le robot, le siège, les buffs, la capacité et la date. Pour comparer, garder ces conditions constantes et changer un seul paramètre à la fois.

## Tumulte — Turmoil Surge

Le Coach doit proposer trois configurations distinctes, sans les confondre avec la Cage :

1. **Garnison de sa propre prison** : sélectionner les trois héros de défense les plus pertinents selon les compétences confirmées et les réglages de garnison.
2. **Renfort d'une prison alliée** : recommander les héros et les troupes à envoyer, en tenant compte des besoins du joueur allié et des consignes de l'alliance.
3. **Défense des deux Tourelles Sentinelles** : préparer une marche dédiée, les effectifs disponibles et le rappel/réaffectation des troupes avant les vagues 10 et 20.

Le plan doit intégrer les vagues ciblant les joueurs connectés (7, 14 et 17 selon les guides consultés), les vagues de siège des tourelles (10 et 20), la coordination des renforts et le retour des troupes après la défense. Les réglages de garnison et l'option « Troops in prison do not defend » doivent être affichés comme vérifications en jeu, pas modifiés automatiquement.

Pour les héros, Minyeon & Taehun (Bombardier) sont un candidat documenté : leur première compétence Tacit Strike annonce +30 % de dégâts contre les ennemis de Turmoil Surge. Le niveau réel de la compétence et son application doivent être vérifiés. Ne pas extrapoler cette compétence à d'autres héros ni supposer qu'un bonus de renfort se transmet à toutes les garnisons sans preuve.

Aucun ratio universel de troupes fiable n'est confirmé par les sources consultées pour le Tumulte. Le Coach doit d'abord demander/obtenir l'effectif disponible, les consignes de défense et les rapports de bataille, puis proposer un ratio expérimental clairement marqué comme tel. Il doit calculer les nombres réels, garder une réserve si les troupes sont réparties entre alliés et éviter de vider une garnison critique.

## Règles de classement et de confiance

- Priorité 1 : compétences et règles confirmées dans l'écran du jeu et les rapports du joueur.
- Priorité 2 : données de profil confirmées (héros, compétences, niveaux, troupes).
- Priorité 3 : sources communautaires récentes, datées et citées.
- Si des guides divergent, afficher la divergence et proposer un test A/B plutôt que choisir arbitrairement.
- Ne pas additionner directement ATQ, létalité, dégâts infligés, réduction de DEF et dégâts reçus comme s'il s'agissait du même pourcentage.
- Ne pas inventer les compétences manquantes, les niveaux, les ratios ou la disponibilité des héros.
- Toute recommandation doit être spécifique au mode et au rôle sélectionnés : Cage leader, Cage participant, Tumulte garnison, Tumulte renfort ou Tumulte tourelles.

## Sources communautaires consultées le 14 décembre 2026

- GuideLOJ, Trial Cage rally leader / joiners, mise à jour 2 décembre 2026 : https://guideloj.com/fr/events/alliance/trial-cage-rally
- Lands of Jail · RUS, Trial Cage mechanics and battle testing: https://loj.dookee.ru/en/knowledge/cage/
- Lands of Jail · RUS, Turmoil Surge waves and defense: https://loj.dookee.ru/en/knowledge/turmoil/
- GuideLOJ, Turmoil Surge: https://guideloj.com/en/events/alliance/turmoil-surge
- Jail of Turan, Turmoil Surge field guide: https://jailofturan.com/en/guides/gameplay

Les guides communautaires ne remplacent pas la vérification en jeu. Toute évolution des mécaniques ou des saisons impose une nouvelle vérification.
