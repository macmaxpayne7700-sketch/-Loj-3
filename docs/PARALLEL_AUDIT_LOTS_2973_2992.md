# Lots 2973–2992 — compatibilité des profils Coach historiques

Branche de travail : `android/rebuild-from-main`

## Travail réalisé

- Ajout dans `ProgressionPlayerProfileTest.kt` d'un test qui reconstruit un document JSON de schéma 1, sans `schemaVersion` ni `calculatorDataMode`.
- Vérification que le codec actuel accepte ce format historique et applique le mode `MIXED`.
- Vérification que les anciens niveaux et stocks sont convertis en observations de calculateur avec leur provenance.
- Vérification que les niveaux/stocks confirmés restent utilisables, tandis que les observations OCR non confirmées ne deviennent pas des valeurs confirmées.
- Mise à jour de `docs/COACH_LOCALIZATION_AUDIT.md`.

## Pourquoi

Les profils sauvegardés avant l'introduction du mode de données et de la provenance doivent rester lisibles après mise à jour. Une simple lecture/écriture d'un profil actuel ne suffisait pas à couvrir réellement le chemin de compatibilité du schéma 1. Le nouveau test exerce explicitement ce chemin historique.

## Validation

- Test ajouté : non exécuté.
- Aucun build, compilation, lint, GitHub Actions ou APK lancé.
- Aucune donnée joueur, capture, compte, session ou donnée Supabase modifiée.
- Les lots représentent le suivi du groupe de travail ; ils ne signifient pas vingt modifications de code indépendantes.

## Suite

Poursuivre les lots 2993–3012 sur la même branche, en conservant la séparation des profils et la compatibilité des sauvegardes.
