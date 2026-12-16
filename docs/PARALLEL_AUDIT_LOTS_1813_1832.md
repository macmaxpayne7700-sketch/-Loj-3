# Groupe 1813–1832 — Coach Cage et fiabilité des données

Branche : `android/rebuild-from-main`  
Lots : **1813 à 1832**  
Statut : **correctif ciblé ajouté ; audit OCR robot complété statiquement**.

## Correctif Coach — Trial Cage

Le conseil Cage distingue maintenant explicitement, dans les sept langues de l'application (FR, EN, DE, TR, RU, ZH, IT) :

- Le score Cage est fondé sur les dégâts infligés. Les bonus de défense ou de PV ne sont pas assimilés à des dégâts.
- ADA est décrit comme un soutien offensif.
- EDWIN est décrit comme un tireur polyvalent : réduction des dégâts, létalité et dégâts tactiques importants au tour 3.
- Les compétences et leurs niveaux réels doivent être vérifiés ; le texte ne prétend pas que ces effets sont automatiquement actifs ou identiques à tous les niveaux.
- Les ratios existants restent des candidats à confirmer par les rapports de bataille, pas des optimums garantis.

Fichiers modifiés :
- `android/app/src/main/java/com/landsofjail/assistant/model/GameModels.kt`
- `android/app/src/test/java/com/landsofjail/assistant/model/TrialCageCoachGuidanceTest.kt`

Un test unitaire couvre la présence de la distinction dégâts / défense-HP et les rôles ADA/EDWIN dans chaque langue.

## Audit OCR robots

Contrôle statique des chemins et tests existants :
- Les robots OCR locaux sont limités aux identités connues et aux statistiques explicitement étiquetées sur la même ligne.
- Les lignes voisines ne doivent pas fournir niveau, puissance ou rareté à un robot.
- Les compétences ne sont pas inventées depuis un chiffre isolé ou la connaissance du jeu.
- Les robots incertains passent par la revue manuelle ; les incertitudes du robot et de chaque compétence sont préservées.
- La persistance et la fusion de robots existent déjà ; aucune modification de données joueur n'a été nécessaire.

Fichiers de référence examinés :
- `LandsOfJailOcrParser.kt`
- `RobotPortraitMatcher.kt`
- `LocalRobotOcrRegressionTest.kt`
- `ROBOT_OCR_PIPELINE_AUDIT.md`

**Limite restante :** la fiabilité réelle de l'extraction des compétences robot doit encore être validée sur un corpus de captures authentiques, avec contrôle de la correspondance carte/compétence. Aucun nouveau niveau ou compétence n'a été inféré.

## Validation et sécurité

- Tests ajoutés, **non exécutés** conformément à la consigne de différer la validation globale.
- Aucun build, lint, APK ou GitHub Actions lancé.
- Aucun changement Supabase, SQL, RLS, compte, profil, capture, sauvegarde ou secret.
- `main` reste inchangée : `592b02bbe25cf575beaa6bb1983b6cbb95f3465a`.

Commit de code : `db04dd4d0cabea930c253348d7cfc80dd444c9ad`.
