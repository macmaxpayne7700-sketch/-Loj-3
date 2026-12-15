# Lots 473 à 477 — Alliance, interface, langues et fonctionnalités de jeu

Branche : `android/rebuild-from-main`
Base : `ffb7440e44269d72a43a9db9df8a10ee911a94bd`

## Lot 473 — départ volontaire et exclusion d'un membre

**AUDITÉ — ABSENT**
- L'API Android expose l'annulation d'une demande d'adhésion en attente, la gestion des rangs et le transfert R5.
- Aucune méthode Android `leaveAlliance` ou `removeAllianceMember` n'a été trouvée dans `SupabaseAuthRepository.kt`.
- Les migrations Alliance présentes couvrent création, transfert R5, rangs, demandes, messages et notifications, mais aucune RPC de départ ou d'exclusion n'apparaît dans l'arborescence.
- Le retrait local du lien d'alliance n'est pas une sortie cloud : il ne faut pas le présenter comme tel.

**BLOQUÉ PAR DÉCISION ET CONCEPTION**
- Définir les pouvoirs R4/R5, le cas du dernier R5, la succession, les demandes/invitations en attente, l'historique des notifications et les courses simultanées.
- Toute implémentation doit être transactionnelle côté serveur et verrouiller l'alliance. Ne pas supprimer profil joueur, sauvegardes, captures, jeton FCM ni historique personnel.

## Lot 474 — transfert de leadership R5

**AUDITÉ — PRÉSENT**
- La RPC verrouille la ligne alliance, vérifie le R5 courant côté serveur et exige que le successeur soit déjà R4.
- L'ancien R5 est rétrogradé et le successeur promu dans la même transaction ; `created_by` est transféré.
- L'interface Android appelle la RPC, puis vérifie que le compte et l'alliance affichés sont toujours ceux de la requête avant d'appliquer les résultats.
- Le transfert est déjà protégé contre l'auto-promotion et les rangs cibles non R4.

**À VALIDER**
- Tests PostgreSQL transactionnels/concurrence, deux transferts simultanés, suppression/changement de rang du R4 pendant l'opération et comportement réel sur le projet distant.
- Aucune migration n'a été appliquée pendant ce lot.

## Lot 475 — langues disponibles dans l'interface

**AUDITÉ — ÉCART CONFIRMÉ**
- Le menu de langue de `SettingsScreen.kt` utilise `AppLanguage.entries`.
- Les textes de réglages et l'énumération `AppLanguage` couvrent actuellement FR, EN, DE, TR, RU et ZH.
- Les chaînes Alliance comportent parfois des variantes IT/JA/KO, mais leur fonction de sélection ne bascule que sur les six valeurs de l'énumération.
- IT/JA/KO ne sont donc pas des langues sélectionnables de l'application à ce stade. L'espagnol reste exclu selon la décision produit déjà enregistrée.

**À FAIRE**
- Ajouter IT/JA/KO de façon cohérente à l'énumération, au menu, aux textes d'interface et aux notifications ; vérifier les chaînes manquantes avec fallback explicite. Ne pas exposer une langue partiellement traduite comme complète.

## Lot 476 — Robot et édition manuelle

**AUDITÉ — PRÉSENT PARTIELLEMENT**
- `RobotsScreen.kt` expose liste, ajout, modification et suppression manuels.
- Les champs visibles couvrent nom, niveau, puissance, rareté et compétences.
- L'ouverture d'un robot incertain ne retire pas les alertes ; l'utilisateur doit confirmer explicitement avoir vérifié toutes les données.
- Le parseur OCR robot détaillé reste absent : la présence de l'écran manuel ne prouve pas l'extraction automatique des statistiques.

**À FAIRE**
- Présentation Robot harmonisée avec les héros, validation de l'expérience utilisateur et tests de conservation des incertitudes.
- OCR robot uniquement après constitution d'un corpus anonymisé et annoté.

## Lot 477 — tableau de bord et fonctionnalités manquantes

**AUDITÉ — PRÉSENCE / ABSENCE**
- `DashboardScreen.kt` et `SettingsScreen.kt` existent.
- Aucun écran dédié Ideas ou Codes n'a été trouvé dans l'arborescence Android examinée.
- La boutique externe GamerMall est déjà présente dans les réglages ; elle ouvre le lien externe et n'implique pas de paiement intégré.
- La comparaison pixel/fonctionnelle complète avec l'ancien dépôt reste à effectuer pour les icônes saison/ressources, le tableau de bord, les idées, les codes, les boutons d'information et la déconnexion.

**À FAIRE**
- Comparaison contrôlée ancien dépôt vs branche cible, écran par écran, puis réintégration par petits lots avec tests et traduction.
- Pas de création de fausses fonctionnalités Ideas/Codes ni d'entitlements d'achat sans spécification.

## Bilan

- **AUDITÉ :** transfert R5, UI Robot, réglages/langues, dashboard et périmètre Alliance.
- **ABSENT CONFIRMÉ :** RPC/API départ et exclusion cloud ; sélection UI IT/JA/KO ; écrans Ideas/Codes dédiés.
- **À FAIRE :** conception transactionnelle sortie/exclusion, traduction complète, OCR Robot annoté, comparaison ancien dépôt.
- **BLOQUÉ :** règles produit de départ/exclusion et validation serveur distante.
- **NON EXÉCUTÉ :** aucun test, lint, build, workflow GitHub Actions ou APK.
- **NON TOUCHÉ :** données locales/cloud, profils, captures, secrets, migrations appliquées et projet Supabase.
- `main` intact ; lots K et N réservés à la validation finale et à la génération APK.
